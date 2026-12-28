package dev.besslab.ems;

import com.digitalpetri.modbus.exceptions.ModbusException;
import com.digitalpetri.modbus.exceptions.ModbusResponseException;
import dev.besslab.modbus.SiteServer;
import dev.besslab.plan.RegisterMap;
import dev.besslab.plan.Signal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The boss. It knows the site only through Modbus. Once a second it looks at all signals and does the next step towards what
 * was asked: battery on, inverter on, power; or the same way back.
 */
public final class Ems implements AutoCloseable {

    /** The bits of model 802 that are alarms; the others are warnings, such as "empty". */
    private static final int BATTERY_ALARMS = 1 << 1 | 1 << 3 | 1 << 5 | 1 << 7 | 1 << 9 | 1 << 11 | 1 << 18 | 1 << 20 | 1 << 22 | 1 << 25;

    private static final int BATTERY_OFF = 1;
    private static final int BATTERY_ON = 3;
    private static final int INVERTER_OFF = 0;
    private static final int INVERTER_STARTING = 2;
    private static final int INVERTER_RUNNING = 3;

    private final Map<String, SunSpecClient> devices = new HashMap<>();
    private Map<String, Double> values = Map.of();
    private boolean run;
    private double wishKw;
    private long life;
    private String problem = "";

    public Ems(String host, int bmsPort, int pcsPort, int meterPort) throws ModbusException {
        try {
            devices.put("BMS", new SunSpecClient("BMS", host, bmsPort));
            devices.put("PCS", new SunSpecClient("PCS", host, pcsPort));
            devices.put("METER", new SunSpecClient("METER", host, meterPort));
        } catch (ModbusException e) {
            close();
            throw e;
        }
    }

    /** Without a network, for the web page. */
    public Ems(SiteServer server) throws ModbusException {
        for (String device : List.of("BMS", "PCS", "METER")) {
            devices.put(device, new SunSpecClient(device, server.line(device)));
        }
    }

    /** Asks for this power; plus means into the grid. The start happens by itself, step by step. */
    public void power(double kw) {
        problem = "";
        wishKw = kw;
        run = true;
    }

    /** Asks for the way back: power to zero, inverter off, battery off. */
    public void rest() {
        wishKw = 0;
        run = false;
    }

    /** One look and one step. Call it once a second. */
    public void tick() {
        try {
            look();
        } catch (ModbusException e) {
            stopBecause("Nu mai răspunde un aparat: " + e.getMessage());
            values = Map.of();
            try {
                devices.get("PCS").writePower(0); // blind, so no power
            } catch (ModbusException gone) {
                // The inverter does not hear us either. It stops by itself after 10 seconds of silence.
            }
            return;
        }
        try {
            life = (life + 1) % 60_000;
            devices.get("BMS").write(802, "CtrlHb", life);
            devices.get("PCS").write(715, "ControllerHb", life);
            if (value("P08") != 0 || ((int) value("B12") & BATTERY_ALARMS) != 0) {
                stopBecause("Alarmă: un om trebuie să se uite");
            } else {
                next();
            }
        } catch (ModbusResponseException e) {
            stopBecause("Comandă refuzată, cod " + e.getExceptionCode());
        } catch (ModbusException e) {
            stopBecause("Comanda nu a ajuns: " + e.getMessage());
        }
    }

    private void next() throws ModbusException {
        int battery = (int) value("B10");
        int inverter = (int) value("P07");
        if (run) {
            if (battery == BATTERY_OFF) {
                devices.get("BMS").write(802, "SetOp", 1);
            } else if (battery == BATTERY_ON && inverter == INVERTER_OFF) {
                devices.get("PCS").write(715, "OpCtl", 1);
            } else if (inverter == INVERTER_RUNNING) {
                devices.get("PCS").writePower(wishKw * 1000);
            }
        } else if (inverter == INVERTER_RUNNING || inverter == INVERTER_STARTING) {
            devices.get("PCS").writePower(0);
            if (Math.abs(value("P01")) < 1000) {
                devices.get("PCS").write(715, "OpCtl", 0);
            }
        } else if (inverter == INVERTER_OFF && battery == BATTERY_ON) {
            devices.get("BMS").write(802, "SetOp", 2);
        }
    }

    /** A person has looked at the site and clears the alarms. Nothing starts because of that. */
    public void resetAlarms() throws ModbusException {
        devices.get("PCS").write(715, "AlarmReset", 1);
        devices.get("BMS").write(802, "AlmRst", 1);
        problem = "";
    }

    private void stopBecause(String why) {
        problem = why;
        rest();
    }

    private void look() throws ModbusException {
        Map<String, Double> seen = new HashMap<>();
        for (String device : List.of("BMS", "PCS", "METER")) {
            Map<String, Double> points = new HashMap<>();
            for (int model : RegisterMap.DEVICES.get(device)) {
                if (model != 1) {
                    points.putAll(devices.get(device).read(model));
                }
            }
            Signal.all().stream().filter(one -> one.device().equals(device) && points.containsKey(one.name())).forEach(one -> seen.put(one.id(), points.get(one.name())));
        }
        values = Map.copyOf(seen);
    }

    /** The last value of a signal in its own unit, for example "B01"; NaN when there is none. */
    public double value(String id) {
        return values.getOrDefault(id, Double.NaN);
    }

    /** Why it stopped by itself, or nothing. */
    public String problem() {
        return problem;
    }

    @Override
    public void close() throws ModbusException {
        for (SunSpecClient one : devices.values()) {
            one.close();
        }
    }
}
