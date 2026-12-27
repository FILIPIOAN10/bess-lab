package dev.besslab.check;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import dev.besslab.modbus.Ports;
import dev.besslab.check.Check.Status;
import dev.besslab.ems.Ems;
import dev.besslab.modbus.SiteServer;
import dev.besslab.sim.Battery;
import dev.besslab.sim.Fault;
import dev.besslab.sim.SimTools;
import dev.besslab.sim.Site;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

@Execution(ExecutionMode.CONCURRENT)
class FunctionTestTest {

    static Stream<Arguments> healthySites() {
        Site highVoltage = new Site(new Battery(60, 25), 25);
        highVoltage.gridVolt(415);
        return Stream.of(arguments("usual", new Site(new Battery(60, 25), 25)), arguments("cold", new Site(new Battery(60, 5), 5)),
                arguments("hot", new Site(new Battery(60, 38), 38)), arguments("415 V", highVoltage),
                arguments("cells", new Site(new Battery(60, 25).withCell(17, 0.97).withCell(120, 0.98), 25)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("healthySites")
    void aHealthySitePassesEverything(String name, Site site) throws Exception {
        List<Check> checks = run(site, server -> {});
        assertThat(checks).hasSize(16).allSatisfy(one -> assertThat(one.status()).as(one.toString()).isEqualTo(Status.PASSED));
    }

    static Stream<Arguments> faultySites() {
        return Stream.of(arguments(Fault.PRECHARGE_SKIPPED, "T01"), arguments(Fault.POWER_LIMIT, "T02"), arguments(Fault.NO_RAMP, "T03"),
                arguments(Fault.ACCEPTS_TOO_MUCH, "T05"), arguments(Fault.CONTACTORS_STUCK, "T04 T08"), arguments(Fault.IGNORES_SILENCE, "T06"),
                arguments(Fault.BUTTON_WIRE_MISSING, "T08"), arguments(Fault.RESTARTS_ALONE, "T10"), arguments(Fault.IGNORES_LIMITS, "T11 T12"),
                arguments(Fault.WEAK_CELL, "T13"), arguments(Fault.FAN_OFF, "T14"), arguments(Fault.LOOSE_CABLE, "T15"), arguments(Fault.HIGH_LOSSES, "T16"));
    }

    @ParameterizedTest(name = "{0} -> {1}")
    @MethodSource("faultySites")
    void eachFaultFailsItsOwnTestAndNoOther(Fault fault, String expected) throws Exception {
        Site site = new Site(new Battery(60, 25), 25);
        site.inject(fault);
        List<Check> checks = run(site, server -> {});
        assertThat(failed(checks)).as(checks.stream().map(Check::toString).collect(Collectors.joining("\n"))).isEqualTo(expected);
        if (fault == Fault.WEAK_CELL) {
            assertThat(checks.get(12).lookAt()).contains("celula 118");
        }
    }

    @Test
    void everyFaultIsTried() {
        assertThat(faultySites().map(one -> one.get()[0])).containsExactlyInAnyOrder((Object[]) Fault.values());
    }

    @Test
    void anAlarmThatNeverComesIsFound() throws Exception {
        assertThat(failed(run(new Site(new Battery(60, 25), 25), server -> server.makeWrong("P08", alarm -> 0)))).contains("T09");
    }

    @Test
    void aSiteThatDoesNotStartFailsTheStartAndTheRestIsNotTested() throws Exception {
        Site site = new Site(new Battery(60, 25), 25);
        site.pressButton();
        List<Check> checks = run(site, server -> {});
        assertThat(failed(checks)).isEqualTo("T01");
        assertThat(checks.stream().filter(one -> one.status() == Status.NOT_TESTED)).hasSize(15);
    }

    private static String failed(List<Check> checks) {
        return checks.stream().filter(one -> one.status() == Status.FAILED).map(Check::id).collect(Collectors.joining(" "));
    }

    private static List<Check> run(Site site, Consumer<SiteServer> faults) throws Exception {
        int[] ports = {Ports.free(), Ports.free(), Ports.free()};
        try (SiteServer server = new SiteServer(site, ports[0], ports[1], ports[2], ports[0])) {
            faults.accept(server);
            try (Ems ems = new Ems("127.0.0.1", ports[0], ports[1], ports[2])) {
                SimTools person = new SimTools(site, 1);
                return new FunctionTest(ems, person, person, () -> server.step(1)).run();
            }
        }
    }
}
