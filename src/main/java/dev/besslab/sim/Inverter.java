package dev.besslab.sim;

import dev.besslab.plan.Plant;
import java.util.EnumSet;
import java.util.Set;

/** When the inverter runs and which power it aims at. */
public final class Inverter {

    /** The numbers are those of SunSpec, model 701. */
    public enum State {
        OFF(0), STARTING(2), RUNNING(3), SHUTTING_DOWN(5), FAULT(6);

        public final int code;

        State(int code) {
            this.code = code;
        }
    }

    /** The numbers are the bits of SunSpec, model 701. */
    public enum Alarm {
        DC_DISCONNECT(3), GRID_DISCONNECT(4), MANUAL_SHUTDOWN(6);

        public final int bit;

        Alarm(int bit) {
            this.bit = bit;
        }
    }

    /** Without a sign of life from the EMS for so long, the power goes to zero. */
    public static final double SILENCE_SECONDS = 10;
    public static final double KW_PER_SECOND = 20;
    private static final double START_SECONDS = 5;
    private static final double FILLS_IN_SECONDS = 0.6;
    private static final double EMPTIES_IN_SECONDS = 60;

    private final Set<Alarm> alarms = EnumSet.noneOf(Alarm.class);
    private State state = State.OFF;
    private double starting;
    private double silence;
    private double setpoint;
    private boolean enabled;
    private double kw;
    private double dcVolt;
    private double acceptsKw = Plant.POWER_KW;
    private double givesKw = Double.MAX_VALUE;
    private double kwPerSecond = KW_PER_SECOND;
    private double cableOhm = Plant.CABLE_OHM;
    private boolean noticesSilence = true;

    /** @throws IllegalStateException when it cannot start now */
    void start(boolean gridOn) {
        if (state == State.RUNNING || state == State.STARTING) {
            return;
        }
        if (state != State.OFF || !alarms.isEmpty() || dcVolt < Plant.PCS_DC_VOLT_MIN || !gridOn) {
            throw new IllegalStateException("no battery, no grid or an alarm");
        }
        state = State.STARTING;
        starting = 0;
        silence = 0;
    }

    public void stop() {
        if (state == State.RUNNING || state == State.STARTING) {
            state = State.SHUTTING_DOWN;
        }
    }

    /** @throws IllegalArgumentException when it is more than the inverter can do */
    public void setpoint(double newKw) {
        if (Math.abs(newKw) > acceptsKw) {
            throw new IllegalArgumentException("more than " + Plant.POWER_KW + " kW");
        }
        setpoint = newKw;
    }

    public void enable(boolean on) {
        enabled = on;
    }

    public void signOfLife() {
        silence = 0;
    }

    void inject(Fault fault, double size) {
        switch (fault) {
            case POWER_LIMIT -> givesKw = size;
            case NO_RAMP -> kwPerSecond = 10_000;
            case ACCEPTS_TOO_MUCH -> acceptsKw = 150;
            case IGNORES_SILENCE -> noticesSilence = false;
            case LOOSE_CABLE -> cableOhm = Plant.CABLE_OHM + size;
            default -> { }
        }
    }

    /** Only a faulty one does this. */
    void restartAlone() {
        alarms.clear();
        state = State.RUNNING;
        enabled = true;
    }

    void trip(Alarm why) {
        alarms.add(why);
        state = State.FAULT;
        kw = 0;
        enabled = false;
    }

    public void reset() {
        alarms.clear();
        if (state == State.FAULT) {
            state = State.OFF;
        }
    }

    /** The power it aims at in this moment. It changes in a ramp, never at once. */
    double aim(double seconds, boolean batteryOn, boolean gridOn) {
        if (state != State.OFF && state != State.FAULT) {
            if (!batteryOn) {
                trip(Alarm.DC_DISCONNECT);
            } else if (!gridOn) {
                trip(Alarm.GRID_DISCONNECT);
            }
        }
        silence += seconds;
        if (noticesSilence && silence > SILENCE_SECONDS) {
            enabled = false;
        }
        if (state == State.STARTING && (starting += seconds) >= START_SECONDS) {
            state = State.RUNNING;
        }
        double goal = state == State.RUNNING && enabled ? Math.clamp(setpoint, -givesKw, givesKw) : 0;
        double most = kwPerSecond * seconds;
        kw += Math.clamp(goal - kw, -most, most);
        if (state == State.SHUTTING_DOWN && kw == 0) {
            state = State.OFF;
        }
        return kw;
    }

    /** What really flowed can be less, when the guard of the battery says no. */
    void flowed(double realKw) {
        kw = realKw;
    }

    /** Its capacitors: filled slowly through the resistor, and empty only minutes after the contactors have opened. */
    void link(double seconds, Bms bms, Battery battery) {
        if (bms.closed()) {
            dcVolt = battery.volt() - battery.amps() * cableOhm;
        } else if (bms.k3()) {
            dcVolt += (battery.volt() - dcVolt) * (1 - Math.exp(-seconds / FILLS_IN_SECONDS));
        } else {
            dcVolt *= Math.exp(-seconds / EMPTIES_IN_SECONDS);
        }
    }

    public State state() {
        return state;
    }

    public Set<Alarm> alarms() {
        return Set.copyOf(alarms);
    }

    public double setpoint() {
        return setpoint;
    }

    public boolean enabled() {
        return enabled;
    }

    public double dcVolt() {
        return dcVolt;
    }
}
