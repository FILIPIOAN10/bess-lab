package dev.besslab.plan;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import dev.besslab.plan.RegisterMap.Register;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

/** Looks for mistakes in the plan before anything is built on it. */
class PlanTest {

    private static final Map<String, Signal> SIGNALS = Signal.all().stream().collect(Collectors.toMap(Signal::id, Function.identity()));
    private static final Map<String, Map<String, String>> DEFECTS = Table.read("answers/defects.csv").stream()
            .collect(Collectors.toMap(row -> row.get("id"), Function.identity()));

    @Test
    void theBatteryIsWhatTheDiagramSays() throws Exception {
        assertThat(Plant.nominalVolt()).isEqualTo(768);
        assertThat(Plant.CELLS * Plant.CELL_VOLT_MIN).isCloseTo(672, within(0.01));
        assertThat(Plant.CELLS * Plant.CELL_VOLT_MAX).isCloseTo(864, within(0.01));
        assertThat(Plant.nominalKwh()).isCloseTo(215, within(0.1));
        assertThat(Plant.usableKwh()).isCloseTo(200, within(0.1));
        assertThat(Plant.gridAmps(Plant.APPARENT_KVA)).isCloseTo(159, within(0.5));
        assertThat(Plant.batteryAmps(672)).isCloseTo(152, within(0.5));
        assertThat(Files.readString(Path.of("docs/schema.svg"))).contains("768 V", "672 … 864 V, maxim 152 A", "215 kWh", "folosim 200 kWh", "maxim 159 A", "200/5 A",
                "întrerupător 200 A", "250 A, 1000 V");
    }

    @Test
    void theEquipmentFitsTogether() {
        assertThat(Plant.gridAmps(Plant.APPARENT_KVA)).isLessThan(Plant.BREAKER_AMPS).isLessThan(Plant.CURRENT_TRANSFORMER_AMPS);
        assertThat(Plant.batteryAmps(Plant.CELLS * Plant.CELL_VOLT_MIN) * 1.25).isLessThan(Plant.DC_FUSE_AMPS);
        assertThat(Plant.CELLS * Plant.CELL_VOLT_MAX).isLessThan(Plant.DC_FUSE_VOLT).isLessThan(Plant.PCS_DC_VOLT_MAX);
        assertThat(Plant.CELLS * Plant.CELL_VOLT_MIN).isGreaterThan(Plant.PCS_DC_VOLT_MIN);
        assertThat(Plant.PCS_DC_VOLT_MIN).as("an inverter without a transformer needs more than the peak of the grid, here with 5% more grid voltage")
                .isGreaterThan(Plant.GRID_VOLT * 1.05 * Math.sqrt(2));
    }

    @Test
    void theAddressesAreThoseOfSunSpec() {
        for (String device : RegisterMap.DEVICES.keySet()) {
            RegisterMap map = RegisterMap.of(device);
            assertThat(map.all().values().stream().mapToInt(Register::size).sum()).as("no gap and no overlap in " + device).isEqualTo(map.end() - RegisterMap.START - 2);
        }
        // Counted by hand: "SunS" 2, model 1 has 68 registers, then the offset inside the model.
        assertThat(RegisterMap.of("BMS").get(802, "SoC").address()).isEqualTo(40_000 + 2 + 68 + 11);
        assertThat(RegisterMap.of("BMS").get(803, "ModTmpMax").address()).isEqualTo(40_000 + 2 + 68 + 64 + 4);
        assertThat(RegisterMap.of("PCS").get(701, "W").address()).isEqualTo(40_000 + 2 + 68 + 10);
        assertThat(RegisterMap.of("METER").get(203, "W").address()).isEqualTo(40_000 + 2 + 68 + 18);
        // The lengths in the SunSpec documents, plus the two registers in front: 153, 65, 43 with one DC port, 7, and 62 for the battery.
        RegisterMap pcs = RegisterMap.of("PCS");
        assertThat(pcs.get(704, "ID").address() - pcs.get(701, "ID").address()).isEqualTo(155);
        assertThat(pcs.get(714, "ID").address() - pcs.get(704, "ID").address()).isEqualTo(67);
        assertThat(pcs.get(715, "ID").address() - pcs.get(714, "ID").address()).isEqualTo(45);
        assertThat(pcs.end() - pcs.get(715, "ID").address()).isEqualTo(9);
        RegisterMap bms = RegisterMap.of("BMS");
        assertThat(bms.get(803, "ID").address() - bms.get(802, "ID").address()).isEqualTo(64);
        assertThat(RegisterMap.of("METER").end()).isEqualTo(40_000 + 2 + 68 + 107);
    }

    @Test
    void everyValueFitsIntoItsRegister() {
        assertThat(SIGNALS).hasSameSizeAs(Signal.all());
        for (Signal one : SIGNALS.values()) {
            Register register = RegisterMap.of(one.device()).get(one.model(), one.point());
            if (one.scale() == null) {
                assertThat(register.type()).as(one.id()).matches("(enum|bitfield|uint).*");
                continue;
            }
            assertThat(register.scaleAt()).as(one.id() + " has a scale").isNotNull();
            double unit = Math.pow(10, one.scale());
            double most = switch (register.type()) {
                case "int16" -> Short.MAX_VALUE;
                case "uint16" -> 65_534;
                case "int32" -> Integer.MAX_VALUE;
                case "uint32", "acc32" -> 4_294_967_294.0;
                default -> throw new IllegalStateException(one.id() + " " + register.type());
            };
            assertThat(one.max() / unit).as(one.id()).isLessThanOrEqualTo(most);
            assertThat(one.min()).as(one.id() + " is negative, but its register is not").isGreaterThanOrEqualTo(register.type().startsWith("int") ? -most * unit : 0);
            if (one.tolerance() != null) {
                assertThat(unit).as(one.id() + " is finer than its tolerance").isLessThanOrEqualTo(one.tolerance());
            }
        }
    }

    @Test
    void commandsCanBeWritten() {
        SIGNALS.values().stream().filter(one -> one.meaning().startsWith("comandă") || one.meaning().contains("trimis de EMS"))
                .forEach(one -> assertThat(RegisterMap.of(one.device()).get(one.model(), one.point()).writable()).as(one.id()).isTrue());
    }

    @Test
    void signalsThatShareAScaleAgree() {
        Signal.all().stream().filter(one -> one.scale() != null)
                .collect(Collectors.groupingBy(one -> one.device() + RegisterMap.of(one.device()).get(one.model(), one.point()).scaleAt()))
                .forEach((where, group) -> assertThat(group.stream().map(Signal::scale).distinct().toList()).as(where + " " + group).hasSize(1));
    }

    @Test
    void everyDefectLeavesEvidence() {
        assertThat(DEFECTS).hasSize(12);
        for (Map<String, String> row : DEFECTS.values()) {
            assertThat(List.of(row.get("evidence").split(" "))).as(row.get("id")).allSatisfy(id -> assertThat(SIGNALS).containsKey(id));
            assertThat(Math.abs(number(row, "normal") - number(row, "faulty"))).as(row.get("id") + " must differ by more than twice the tolerance")
                    .isGreaterThan(2 * number(row, "tolerance"));
        }
    }

    @Test
    void theNumbersOfTheDefectsFollowFromTheBattery() {
        double amps = Plant.batteryAmps(Plant.nominalVolt());
        same("D01", Plant.POWER_KW - Plant.AUXILIARY_KW, -(Plant.POWER_KW - Plant.AUXILIARY_KW));
        same("D03", Plant.POWER_KW - Plant.AUXILIARY_KW, (Plant.POWER_KW - Plant.AUXILIARY_KW) / 2);
        same("D04", Plant.SOC_MAX - Plant.batteryKw() / Plant.nominalKwh() * 100, Plant.SOC_MAX);
        same("D10", Plant.usableKwh(), Plant.kwhWithWeakCell(0.85));
        same("D11", 25 + Plant.warmerBy(Plant.KELVIN_PER_WATT_FAN), 25 + Plant.warmerBy(Plant.KELVIN_PER_WATT_NO_FAN));
        same("D12", Plant.CABLE_OHM * amps, (Plant.CABLE_OHM + 0.040) * amps);
    }

    @Test
    void theHealthyCasesAreHealthy() {
        assertThat(Table.read("answers/healthy.csv")).hasSize(4);
        assertThat(38 + Plant.warmerBy(Plant.KELVIN_PER_WATT_FAN)).isBetween(39.5, 41.0);
        assertThat(Plant.kwhWithWeakCell(0.97)).isEqualTo(Plant.usableKwh());
    }

    @Test
    void theListsForPeopleAreUpToDate() throws Exception {
        assertThat(DocsApp.signals()).as("run DocsApp").isEqualTo(Files.readString(DocsApp.SIGNALS));
        assertThat(DocsApp.defects()).as("run DocsApp").isEqualTo(Files.readString(DocsApp.DEFECTS));
    }

    private static void same(String defect, double normal, double faulty) {
        assertThat(number(DEFECTS.get(defect), "normal")).as(defect + " normal").isCloseTo(normal, within(0.05));
        assertThat(number(DEFECTS.get(defect), "faulty")).as(defect + " faulty").isCloseTo(faulty, within(0.05));
    }

    private static double number(Map<String, String> row, String column) {
        return Double.parseDouble(row.get(column));
    }
}
