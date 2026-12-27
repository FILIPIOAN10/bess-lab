package dev.besslab.sim;

import dev.besslab.plan.Plant;
import java.util.EnumSet;
import java.util.Set;

/**
 * The guard of the battery. It has two lines of defence. First it asks the inverter to stop. If a value still gets
 * dangerous, it opens the contactors itself, and they stay open until a person resets the alarm.
 */
public final class Bms {

    public static final double CELSIUS_MAX = 50;
    public static final double CELSIUS_MIN_CHARGE = 0;
    public static final double CELSIUS_MIN_DISCHARGE = -10;

    public static final double TRIP_CELL_VOLT_LOW = 2.5;
    public static final double TRIP_CELL_VOLT_HIGH = 3.65;
    public static final double TRIP_CELSIUS = 55;
    public static final double TRIP_AMPS = 180;

    /** After "empty" or "full" the level must first move this far back. Otherwise it would switch on and off all the time. */
    static final double BACK_BY = 2;

    public enum Alarm { CELL_VOLT_LOW, CELL_VOLT_HIGH, OVER_TEMP, OVER_CURRENT }

    private final Set<Alarm> alarms = EnumSet.noneOf(Alarm.class);
    private boolean closed = true;
    private double emptyAt = Double.NaN;
    private double fullAt = Double.NaN;

    /** Looks at the battery once. */
    void watch(Battery battery) {
        double soc = battery.soc();
        if (soc <= Plant.SOC_MIN || battery.cellVoltMin() <= Plant.CELL_VOLT_MIN) {
            emptyAt = soc;
        } else if (soc >= emptyAt + BACK_BY) {
            emptyAt = Double.NaN;
        }
        if (soc >= Plant.SOC_MAX || battery.cellVoltMax() >= Plant.CELL_VOLT_MAX) {
            fullAt = soc;
        } else if (soc <= fullAt - BACK_BY) {
            fullAt = Double.NaN;
        }
        raise(battery.cellVoltMin() < TRIP_CELL_VOLT_LOW, Alarm.CELL_VOLT_LOW);
        raise(battery.cellVoltMax() > TRIP_CELL_VOLT_HIGH, Alarm.CELL_VOLT_HIGH);
        raise(battery.hottest() > TRIP_CELSIUS, Alarm.OVER_TEMP);
        raise(Math.abs(battery.amps()) > TRIP_AMPS, Alarm.OVER_CURRENT);
    }

    private void raise(boolean dangerous, Alarm alarm) {
        if (dangerous) {
            alarms.add(alarm);
            closed = false;
        }
    }

    public boolean mayDischarge(Battery battery) {
        return closed && Double.isNaN(emptyAt) && battery.hottest() < CELSIUS_MAX && battery.coldest() > CELSIUS_MIN_DISCHARGE;
    }

    public boolean mayCharge(Battery battery) {
        return closed && Double.isNaN(fullAt) && battery.hottest() < CELSIUS_MAX && battery.coldest() > CELSIUS_MIN_CHARGE;
    }

    public boolean closed() {
        return closed;
    }

    public Set<Alarm> alarms() {
        return Set.copyOf(alarms);
    }

    /** A person has looked and presses "reset". If the danger is still there, the next look opens the contactors again. */
    public void reset() {
        alarms.clear();
        closed = true;
    }
}
