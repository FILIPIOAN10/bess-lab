package dev.besslab.sim;

import dev.besslab.plan.Plant;
import java.util.EnumSet;
import java.util.Set;

/** Everything on the diagram: cabinet, inverter, meter, the breaker Q1 and the red button S1. One step after the other. */
public final class Site {

    private static final double NOT_UNDER_LOAD_AMPS = 5;

    private final Cabinet cabinet;
    private final Inverter inverter = new Inverter();
    private final Set<Fault> faults = EnumSet.noneOf(Fault.class);
    private boolean buttonPressed;
    private boolean q1 = true;
    private double gridVolt = Plant.GRID_VOLT;
    private double exportedKwh;
    private double importedKwh;
    private long secondsAlive;

    public Site(Battery battery, double ambient) {
        cabinet = new Cabinet(battery, ambient, new Bms());
    }

    public void inject(Fault fault) {
        inject(fault, fault.usual);
    }

    public synchronized void inject(Fault fault, double size) {
        faults.add(fault);
        inverter.inject(fault, size);
        cabinet.bms().inject(fault);
        switch (fault) {
            case ACCEPTS_TOO_MUCH -> cabinet.mostKw(150);
            case IGNORES_LIMITS -> cabinet.disobedient();
            case HIGH_LOSSES -> cabinet.efficiency(size);
            case WEAK_CELL -> cabinet.battery().withCell(117, size);
            case FAN_OFF -> cabinet.battery().cooling(size);
            default -> { }
        }
    }

    public synchronized void step(double seconds) {
        Bms bms = cabinet.bms();
        inverter.link(seconds, bms, cabinet.battery());
        bms.precharge(seconds, cabinet.battery().volt(), inverter.dcVolt());
        cabinet.step(inverter.aim(seconds, bms.closed(), q1), seconds);
        inverter.flowed(cabinet.gridKw());
        exportedKwh += Math.max(0, meterKw()) * seconds / 3600;
        importedKwh += Math.max(0, -meterKw()) * seconds / 3600;
        secondsAlive += Math.round(seconds);
    }

    /** At the meter the fan and the control are missing. Behind an open Q1 it sees nothing. */
    public double meterKw() {
        return q1 ? cabinet.gridKw() - Plant.AUXILIARY_KW : 0;
    }

    public void connect() {
        if (buttonPressed || cabinet.bms().state() == Bms.State.FAULT) {
            throw new IllegalStateException("red button or alarm");
        }
        cabinet.bms().connect();
    }

    /** Contactors do not like to open while current flows: the arc wears them out. */
    public void disconnect() {
        if (Math.abs(cabinet.battery().amps()) > NOT_UNDER_LOAD_AMPS) {
            throw new IllegalStateException("current flows");
        }
        cabinet.bms().disconnect();
    }

    public void start() {
        inverter.start(q1);
    }

    /** Somebody presses S1. By wire, without any computer: inverter off, contactors open, Q1 open. */
    public synchronized void pressButton() {
        buttonPressed = true;
        q1 = false;
        inverter.trip(Inverter.Alarm.MANUAL_SHUTDOWN);
        if (!faults.contains(Fault.BUTTON_WIRE_MISSING)) {
            cabinet.bms().disconnect();
        }
    }

    /** Somebody has looked, turns the button back and closes Q1 by hand. Nothing starts by itself. */
    public synchronized void releaseButton() {
        buttonPressed = false;
        q1 = true;
        if (faults.contains(Fault.RESTARTS_ALONE)) {
            cabinet.bms().connectAtOnce();
            inverter.restartAlone();
        }
    }

    public synchronized void gridVolt(double volt) {
        gridVolt = volt;
    }

    public double gridVolt() {
        return q1 ? gridVolt : 0;
    }

    public double gridHz() {
        return q1 ? 50 : 0;
    }

    /** Inside the cabinet of the inverter: warmer than outside, and more so when it works. */
    public double cabinetTemp() {
        return cabinet.ambient() + 5 + 15 * Math.abs(cabinet.gridKw()) / Plant.POWER_KW;
    }

    /** The three phases added up, as SunSpec wants it. */
    public double inverterAmps() {
        return amps(cabinet.gridKw());
    }

    public double meterAmps() {
        return amps(meterKw());
    }

    private double amps(double kw) {
        return gridVolt() == 0 ? 0 : 3 * Math.abs(kw) * 1000 / (Math.sqrt(3) * gridVolt());
    }

    public Cabinet cabinet() {
        return cabinet;
    }

    public Inverter inverter() {
        return inverter;
    }

    public double exportedKwh() {
        return exportedKwh;
    }

    public double importedKwh() {
        return importedKwh;
    }

    public long secondsAlive() {
        return secondsAlive;
    }
}
