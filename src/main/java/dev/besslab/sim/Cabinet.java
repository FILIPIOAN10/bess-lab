package dev.besslab.sim;

import dev.besslab.plan.Plant;

/**
 * Battery, guard and an inverter that has only its losses so far. Starting, ramps and communication come in stage 2.
 * Plus means: into the grid.
 */
public final class Cabinet {

    private final Battery battery;
    private final Bms bms = new Bms();
    private final double ambient;
    private double gridKw;
    private double seconds;
    private double outKwh;
    private double inKwh;
    private boolean obeysBms = true;

    public Cabinet(Battery battery, double ambient) {
        this.battery = battery;
        this.ambient = ambient;
    }

    /** An inverter that does not listen to the guard. Only the contactors can stop it. */
    Cabinet disobedient() {
        obeysBms = false;
        return this;
    }

    /** One moment with this wish for power. The inverter gives less when it must. */
    public void step(double wishKw, double forSeconds) {
        double kw = Math.clamp(wishKw, -Plant.POWER_KW, Plant.POWER_KW);
        boolean allowed = kw > 0 ? bms.mayDischarge(battery) : bms.mayCharge(battery);
        gridKw = bms.closed() && (allowed || !obeysBms) ? kw : 0;
        battery.step(gridKw > 0 ? gridKw / Plant.PCS_EFFICIENCY : gridKw * Plant.PCS_EFFICIENCY, ambient, forSeconds);
        bms.watch(battery);
        seconds += forSeconds;
        outKwh += Math.max(0, gridKw) * forSeconds / 3600;
        inKwh += Math.max(0, -gridKw) * forSeconds / 3600;
    }

    public Battery battery() {
        return battery;
    }

    public Bms bms() {
        return bms;
    }

    /** What flows at the inverter, without fan and control. */
    public double gridKw() {
        return gridKw;
    }

    /** At the meter the fan and the control are missing. */
    public double meterKw() {
        return gridKw - Plant.AUXILIARY_KW;
    }

    public double hours() {
        return seconds / 3600;
    }

    public double outKwh() {
        return outKwh;
    }

    public double inKwh() {
        return inKwh;
    }
}
