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

    public enum Alarm { CELL_VOLT_LOW, CELL_VOLT_HIGH, OVER_TEMP, OVER_CURRENT, PRECHARGE }

    /** The numbers are those of SunSpec, model 802. */
    public enum State {
        DISCONNECTED(1), INITIALIZING(2), CONNECTED(3), FAULT(99);

        public final int code;

        State(int code) {
            this.code = code;
        }
    }

    private static final double PRECHARGE_SECONDS = 3;
    private static final double PRECHARGE_GIVES_UP = 6;

    private final Set<Alarm> alarms = EnumSet.noneOf(Alarm.class);
    private State state = State.DISCONNECTED;
    private double precharging;
    private boolean skipsPrecharge;
    private boolean stuck;
    private double emptyAt = Double.NaN;
    private double fullAt = Double.NaN;

    /** First K2 and K3 with the resistor, and K1 only when the inverter has nearly the voltage of the battery. */
    void connect() {
        if (state == State.DISCONNECTED) {
            state = skipsPrecharge ? State.CONNECTED : State.INITIALIZING;
            precharging = 0;
        }
    }

    void inject(Fault fault) {
        skipsPrecharge |= fault == Fault.PRECHARGE_SKIPPED;
        stuck |= fault == Fault.CONTACTORS_STUCK;
    }

    /** Skips the start, for sums about the battery alone. */
    void connectAtOnce() {
        state = State.CONNECTED;
    }

    void disconnect() {
        if (state != State.FAULT && !stuck) {
            state = State.DISCONNECTED;
        }
    }

    void precharge(double seconds, double batteryVolt, double inverterVolt) {
        if (state != State.INITIALIZING) {
            return;
        }
        precharging += seconds;
        if (precharging >= PRECHARGE_SECONDS && inverterVolt > 0.95 * batteryVolt) {
            state = State.CONNECTED;
        } else {
            raise(precharging > PRECHARGE_GIVES_UP, Alarm.PRECHARGE);
        }
    }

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
            state = State.FAULT;
        }
    }

    public boolean mayDischarge(Battery battery) {
        return closed() && Double.isNaN(emptyAt) && battery.hottest() < CELSIUS_MAX && battery.coldest() > CELSIUS_MIN_DISCHARGE;
    }

    public boolean mayCharge(Battery battery) {
        return closed() && Double.isNaN(fullAt) && battery.hottest() < CELSIUS_MAX && battery.coldest() > CELSIUS_MIN_CHARGE;
    }

    public State state() {
        return state;
    }

    /** K1 and K2 are closed, so current can flow. */
    public boolean closed() {
        return state == State.CONNECTED;
    }

    public boolean k1() {
        return state == State.CONNECTED;
    }

    public boolean k2() {
        return state == State.CONNECTED || state == State.INITIALIZING;
    }

    public boolean k3() {
        return state == State.INITIALIZING;
    }

    public boolean empty() {
        return !Double.isNaN(emptyAt);
    }

    public boolean full() {
        return !Double.isNaN(fullAt);
    }

    public Set<Alarm> alarms() {
        return Set.copyOf(alarms);
    }

    /** A person has looked and presses "reset". The contactors stay open until somebody connects them again. */
    public void reset() {
        alarms.clear();
        if (state == State.FAULT) {
            state = State.DISCONNECTED;
        }
    }
}
