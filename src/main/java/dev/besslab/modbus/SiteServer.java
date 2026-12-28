package dev.besslab.modbus;

import dev.besslab.plan.Plant;
import dev.besslab.plan.RegisterMap;
import dev.besslab.plan.Signal;
import dev.besslab.sim.Battery;
import dev.besslab.sim.Bms;
import dev.besslab.sim.Inverter;
import dev.besslab.sim.Site;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.DoubleUnaryOperator;

/** Shows the simulated site to the outside: three devices, on three ports as the real ones would be, or without a network. */
public final class SiteServer implements AutoCloseable {

    private final Site site;
    private final RegisterBank bms = new RegisterBank("BMS");
    private final RegisterBank pcs = new RegisterBank("PCS");
    private final RegisterBank meter = new RegisterBank("METER");
    private final Map<String, Device> devices = Map.of("BMS", new Device(bms, this::toBms), "PCS", new Device(pcs, this::toPcs), "METER", new Device(meter, this::toMeter));
    private final List<AutoCloseable> open = new ArrayList<>();
    private final Random noise;
    private final Map<String, DoubleUnaryOperator> wrong = new HashMap<>();
    /** What the meter believes: 1 is right, -1 mounted the wrong way round, 0.5 a wrong ratio. */
    private double currentTransformer = 1;
    private double exportedKwh;
    private double importedKwh;

    /** @param seed the same seed gives the same small measuring errors */
    public SiteServer(Site site, int bmsPort, int pcsPort, int meterPort, long seed) throws Exception {
        this(site, seed);
        open.add(new TcpDevice(devices.get("BMS"), bmsPort));
        open.add(new TcpDevice(devices.get("PCS"), pcsPort));
        open.add(new TcpDevice(devices.get("METER"), meterPort));
    }

    /** Without a network, for the web page. Reach the devices with {@link #line}. */
    public SiteServer(Site site, long seed) {
        this.site = site;
        noise = new Random(seed);
        fixed();
        publish();
    }

    /** Straight to one device. */
    public Line line(String device) {
        return devices.get(device);
    }

    /** Makes one signal wrong: the site stays as it is, only the device tells something else. */
    public void makeWrong(String id, DoubleUnaryOperator change) {
        synchronized (site) {
            wrong.put(id, change);
            publish();
        }
    }

    /** The device tells a wrong scale. All signals that share this scale become wrong with it. */
    public void announceScale(String id, int scale) {
        bank(Signal.byId(id)).announceScale(Signal.byId(id).name(), scale);
    }

    public void currentTransformer(double factor) {
        synchronized (site) {
            currentTransformer = factor;
            publish();
        }
    }

    /** Lets time pass and shows the new values. */
    public void step(double seconds) {
        synchronized (site) {
            site.step(seconds);
            double seen = site.meterKw() * currentTransformer;
            exportedKwh += Math.max(0, seen) * seconds / 3600;
            importedKwh += Math.max(0, -seen) * seconds / 3600;
            publish();
        }
    }

    private void toBms(Map<String, Double> values) {
        synchronized (site) {
            values.forEach((name, value) -> {
                switch (name) {
                    case "802.CtrlHb" -> bms.set(name, value);
                    case "802.SetOp" -> {
                        choice(value, 1, 2);
                        if (value == 1) {
                            site.connect();
                        } else {
                            site.disconnect();
                        }
                        bms.set(name, value);
                    }
                    case "802.AlmRst" -> {
                        choice(value, 0, 1);
                        if (value == 1) {
                            site.cabinet().bms().reset();
                        }
                    }
                    default -> throw new IllegalArgumentException(name + " cannot be changed here");
                }
            });
        }
    }

    private void toPcs(Map<String, Double> values) {
        synchronized (site) {
            Inverter inverter = site.inverter();
            values.keySet().stream().filter(name -> !Map.of("704.WSetEna", 1, "704.WSetMod", 1, "704.WSet", 1, "715.OpCtl", 1, "715.ControllerHb", 1, "715.AlarmReset", 1)
                    .containsKey(name)).findAny().ifPresent(name -> {
                        throw new IllegalArgumentException(name + " cannot be changed here");
                    });
            // What can be refused comes first, so that a refused message changes nothing.
            if (values.containsKey("704.WSetMod")) {
                choice(values.get("704.WSetMod"), 1); // only watts, no percent
            }
            if (values.containsKey("704.WSetEna")) {
                choice(values.get("704.WSetEna"), 0, 1);
            }
            if (values.containsKey("704.WSet")) {
                double watt = values.get("704.WSet");
                choice(Double.isNaN(watt) ? 0 : 1, 1);
                inverter.setpoint(watt / 1000);
            }
            if (values.containsKey("704.WSetEna")) {
                inverter.enable(values.get("704.WSetEna") == 1);
            }
            if (values.containsKey("715.ControllerHb")) {
                inverter.signOfLife();
                pcs.set("715.ControllerHb", values.get("715.ControllerHb"));
            }
            if (values.getOrDefault("715.AlarmReset", 0.0) == 1) {
                inverter.reset();
            }
            if (values.containsKey("715.OpCtl")) {
                choice(values.get("715.OpCtl"), 0, 1);
                if (values.get("715.OpCtl") == 1) {
                    site.start();
                } else {
                    inverter.stop();
                }
                pcs.set("715.OpCtl", values.get("715.OpCtl"));
            }
            publish();
        }
    }

    private void toMeter(Map<String, Double> values) {
        throw new IllegalArgumentException("A meter takes no commands");
    }

    private static void choice(double value, double... allowed) {
        for (double one : allowed) {
            if (one == value) {
                return;
            }
        }
        throw new IllegalArgumentException("no such choice: " + value);
    }

    /** Names, scales and settings that do not change. */
    private void fixed() {
        for (Signal one : Signal.all()) {
            if (one.scale() != null) {
                String scaleName = RegisterMap.of(one.device()).nameAt(RegisterMap.of(one.device()).get(one.model(), one.point()).scaleAt());
                bank(one).set(scaleName, one.scale());
            }
        }
        for (var entry : Map.of(bms, "Simulated BMS", pcs, "Simulated PCS", meter, "Simulated meter").entrySet()) {
            entry.getKey().text("1.Mn", "BESS-Lab");
            entry.getKey().text("1.Md", entry.getValue());
            entry.getKey().text("1.SN", "SIM-001");
        }
        bms.set("802.AHRtg_SF", 0);
        bms.set("802.WHRtg_SF", 1);
        bms.set("802.WChaDisChaMax_SF", 1);
        bms.set("802.AHRtg", Plant.CELL_AH);
        bms.set("802.WHRtg", Plant.nominalKwh() * 1000);
        bms.set("802.WChaRteMax", Plant.batteryKw() * 1000);
        bms.set("802.WDisChaRteMax", Plant.batteryKw() * 1000);
        bms.set("802.SoCMin", Plant.SOC_MIN);
        bms.set("802.SoCMax", Plant.SOC_MAX);
        bms.set("802.LocRemCtl", 0);
        bms.set("802.Typ", 4);
        bms.set("803.NStr", 1);
        bms.set("803.StrNMod", Plant.MODULES);
        pcs.set("701.ACType", 2);
        pcs.set("704.WSetMod", 1);
        pcs.set("714.NPrt", 1);
        pcs.set("714.Prt.PrtTyp", 1);
        pcs.set("715.LocRemCtl", 0);
        pcs.set("715.AlarmReset", 0);
        bms.set("802.AlmRst", 0);
    }

    private void publish() {
        Battery battery = site.cabinet().battery();
        Bms guard = site.cabinet().bms();
        Inverter inverter = site.inverter();
        double kw = site.cabinet().gridKw();
        double volt = site.gridVolt();
        double dcAmps = battery.amps();

        exact("B01", battery.soc()); // a calculated value, it does not flicker
        measured("B02", battery.volt());
        measured("B03", dcAmps);
        measured("B04", battery.kw() * 1000);
        measured("B05", battery.cellVoltMin());
        measured("B06", battery.cellVoltMax());
        measured("B07", battery.volt() / Plant.CELLS);
        measured("B08", battery.hottest());
        measured("B09", battery.coldest());
        exact("B10", guard.state().code);
        exact("B11", (guard.k1() ? 1 : 0) | (guard.k2() ? 2 : 0) | (guard.k3() ? 4 : 0));
        exact("B12", alarms(guard, dcAmps));
        exact("B13", site.secondsAlive() % 60_000);

        measured("P01", kw * 1000);
        measured("P02", 0);
        measured("P03", site.inverterAmps());
        measured("P04", volt);
        measured("P05", site.gridHz());
        measured("P06", site.cabinetTemp());
        exact("P07", inverter.state().code);
        exact("P08", inverter.alarms().stream().mapToInt(one -> 1 << one.bit).sum());
        measured("P09", inverter.dcVolt());
        measured("P10", dcAmps);
        exact("P11", inverter.enabled() ? 1 : 0);
        exact("P13", inverter.setpoint() * 1000);
        exact("P16", site.secondsAlive());
        pcs.set("701.St", inverter.state() == Inverter.State.RUNNING ? 1 : 0);

        double meterKw = site.meterKw() * currentTransformer;
        measured("M01", meterKw * 1000);
        measured("M02", meterKw * 1000 / 3);
        measured("M03", meterKw * 1000 / 3);
        measured("M04", meterKw * 1000 / 3);
        measured("M05", volt / Math.sqrt(3));
        measured("M06", site.meterAmps() * Math.abs(currentTransformer));
        measured("M07", site.gridHz());
        exact("M08", exportedKwh * 1000);
        exact("M09", importedKwh * 1000);
    }

    /** The bits of SunSpec, model 802. */
    private static int alarms(Bms guard, double amps) {
        int bits = (guard.empty() ? 1 << 14 : 0) | (guard.full() ? 1 << 16 : 0);
        for (Bms.Alarm alarm : guard.alarms()) {
            bits |= 1 << switch (alarm) {
                case OVER_TEMP -> 1;
                case OVER_CURRENT -> 25;
                case CELL_VOLT_HIGH -> 9;
                case CELL_VOLT_LOW -> 11;
                case PRECHARGE -> 20;
            };
        }
        return bits;
    }

    /** Every instrument is a little wrong, here by at most half of its tolerance. */
    private void measured(String id, double value) {
        Signal one = Signal.byId(id);
        exact(id, value == 0 && !id.startsWith("B") ? 0 : value + Math.clamp(noise.nextGaussian() / 5, -0.5, 0.5) * one.tolerance());
    }

    private void exact(String id, double value) {
        Signal one = Signal.byId(id);
        bank(one).set(one.name(), wrong.getOrDefault(id, same -> same).applyAsDouble(value));
    }

    private RegisterBank bank(Signal one) {
        return switch (one.device()) {
            case "BMS" -> bms;
            case "PCS" -> pcs;
            default -> meter;
        };
    }

    @Override
    public void close() throws Exception {
        for (AutoCloseable one : open) {
            one.close();
        }
    }
}
