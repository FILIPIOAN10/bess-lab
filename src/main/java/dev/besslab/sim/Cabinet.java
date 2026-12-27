package dev.besslab.sim;

import dev.besslab.plan.Plant;

/**
 * The way of the energy: battery, guard and the losses of the inverter. When it starts and how fast it changes is in
 * {@link Inverter}. Plus means: into the grid.
 */
public final class Cabinet {

    private final Battery battery;
    private final Bms bms;
    private final double ambient;
    private double gridKw;
    private double seconds;
    private double outKwh;
    private double inKwh;
    private boolean obeysBms = true;
    private double mostKw = Plant.POWER_KW;
    private double efficiency = Plant.PCS_EFFICIENCY;

    /** Connected and ready, for sums about the battery alone. */
    public Cabinet(Battery battery, double ambient) {
        this(battery, ambient, new Bms());
        bms.connectAtOnce();
    }

    Cabinet(Battery battery, double ambient, Bms bms) {
        this.battery = battery;
        this.ambient = ambient;
        this.bms = bms;
    }

    /** An inverter that does not listen to the guard. Only the contactors can stop it. */
    Cabinet disobedient() {
        obeysBms = false;
        return this;
    }

    void mostKw(double kw) {
        mostKw = kw;
    }

    void efficiency(double share) {
        efficiency = share;
    }

    /** One moment with this wish for power. The inverter gives less when it must. */
    public void step(double wishKw, double forSeconds) {
        double kw = Math.clamp(wishKw, -mostKw, mostKw);
        boolean allowed = kw > 0 ? bms.mayDischarge(battery) : bms.mayCharge(battery);
        gridKw = bms.closed() && (allowed || !obeysBms) ? kw : 0;
        battery.step(gridKw > 0 ? gridKw / efficiency : gridKw * efficiency, ambient, forSeconds);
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

    public double ambient() {
        return ambient;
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
