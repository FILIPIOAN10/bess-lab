package dev.besslab.page;

import com.digitalpetri.modbus.exceptions.ModbusException;
import dev.besslab.ems.Ems;
import dev.besslab.modbus.Ports;
import dev.besslab.modbus.SiteServer;
import dev.besslab.score.HiddenCase;
import dev.besslab.sim.Battery;
import dev.besslab.sim.Site;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;

/** A site that somebody drives by hand from the page. It stops by itself when nobody looks any more. */
final class Drive implements AutoCloseable {

    private static final int SECONDS_BETWEEN_POINTS = 10;
    private static final int MOST_POINTS = 2000;
    static final int PAUSE_MILLIS = 100;
    private static final long NOBODY_LOOKS_MILLIS = 90_000;

    private interface Order {
        void on(Site site, Ems ems) throws Exception;
    }

    private final HiddenCase secret;
    private final Queue<Order> orders = new ArrayDeque<>();
    private final List<Run.Point> points = new ArrayList<>();
    private Map<String, Object> now = Map.of();
    private Map<String, Object> shown = Map.of();
    private int secondsBetween = SECONDS_BETWEEN_POINTS;
    private int seconds;
    private double owed = 1;
    private String note = "";
    private String failure;
    private boolean pressed;
    private boolean revealed;
    private volatile boolean computer = true;
    private volatile int speed = 60;
    private volatile long looked = System.currentTimeMillis();
    private volatile boolean closed;

    Drive(HiddenCase secret) {
        this.secret = secret;
    }

    void start() {
        Thread.ofPlatform().daemon().name("drive").start(() -> {
            try {
                Site site = secret.site();
                int[] ports = {Ports.free(), Ports.free(), Ports.free()};
                try (SiteServer server = new SiteServer(site, ports[0], ports[1], ports[2], secret.seed())) {
                    secret.hide(site, server);
                    try (Ems ems = new Ems("127.0.0.1", ports[0], ports[1], ports[2])) {
                        drive(site, server, ems);
                    }
                }
            } catch (Exception e) {
                synchronized (this) {
                    failure = "Simularea s-a oprit: " + e.getClass().getSimpleName();
                }
            }
        });
    }

    private void drive(Site site, SiteServer server, Ems ems) throws Exception {
        while (!closed) {
            long began = System.currentTimeMillis();
            if (began - looked > NOBODY_LOOKS_MILLIS) {
                closed = true;
            }
            pass(site, server, ems);
            Thread.sleep(Math.max(1, PAUSE_MILLIS - (System.currentTimeMillis() - began)));
        }
    }

    /** Does what was ordered and lets the time of one pause go by on the site. */
    void pass(Site site, SiteServer server, Ems ems) throws Exception {
        for (Order one = next(); one != null; one = next()) {
            try {
                one.on(site, ems);
            } catch (ModbusException e) {
                synchronized (this) {
                    note = "Aparatul a refuzat comanda";
                }
            }
        }
        owed += speed * PAUSE_MILLIS / 1000.0;
        for (; owed >= 1 && !closed; owed--) {
            server.step(1);
            if (computer) {
                ems.tick();
            }
            watch(site, ems);
        }
    }

    private Order next() {
        synchronized (orders) {
            return orders.poll();
        }
    }

    private synchronized void watch(Site site, Ems ems) {
        Battery battery = site.cabinet().battery();
        double kw = site.cabinet().gridKw();
        now = Run.look(site, seconds);
        shown = new LinkedHashMap<>();
        shown.put("meterKw", pair(ems.value("M01") / 1000, site.meterKw()));
        shown.put("soc", pair(ems.value("B01"), battery.soc()));
        shown.put("amps", pair(ems.value("B03"), battery.amps()));
        shown.put("celsius", pair(ems.value("P06"), site.cabinetTemp()));
        shown.put("lostVolt", site.cabinet().bms().closed() && Math.abs(kw) > 90 ? Math.abs(battery.volt() - site.inverter().dcVolt()) : null);
        shown.put("warmer", battery.hottest() - site.cabinet().ambient());
        shown.put("empty", site.cabinet().bms().empty());
        shown.put("full", site.cabinet().bms().full());
        shown.put("outKwh", site.exportedKwh());
        shown.put("inKwh", site.importedKwh());
        if (computer && !ems.problem().isEmpty() && !pressed) {
            note = ems.problem();
        }
        if (seconds++ % secondsBetween == 0) {
            points.add(new Run.Point(seconds / 3600.0, Math.round(kw * 10) / 10.0, Math.round(battery.soc() * 10) / 10.0));
            if (points.size() > MOST_POINTS) {
                // Every second one goes, so a long drive still fits.
                for (int i = points.size() - 1; i > 0; i -= 2) {
                    points.remove(i);
                }
                secondsBetween *= 2;
            }
        }
    }

    private static Map<String, Object> pair(double shown, double real) {
        Map<String, Object> pair = new LinkedHashMap<>();
        pair.put("shown", Double.isNaN(shown) ? null : shown);
        pair.put("real", real);
        return pair;
    }

    /** Something that the person does. @return false when there is no such thing */
    boolean order(String what, String value) {
        switch (what) {
            case "putere" -> {
                double kw;
                try {
                    kw = Double.parseDouble(String.valueOf(value));
                } catch (NumberFormatException e) {
                    return false;
                }
                if (!(Math.abs(kw) <= 100)) {
                    return false;
                }
                give(kw == 0 ? (site, ems) -> ems.rest() : (site, ems) -> ems.power(kw));
            }
            case "buton" -> give((site, ems) -> {
                site.pressButton();
                pressed(true);
            });
            case "rearmeaza" -> give((site, ems) -> {
                site.releaseButton();
                ems.rest();
                ems.resetAlarms();
                pressed(false);
            });
            case "calculator" -> give((site, ems) -> {
                computer = !computer;
                if (computer) {
                    ems.rest(); // back again, but nothing starts by itself
                }
            });
            case "viteza" -> {
                if (value == null || !value.matches("10|60|600")) {
                    return false;
                }
                speed = Integer.parseInt(value);
            }
            case "arata" -> {
                synchronized (this) {
                    revealed = true;
                }
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    private void give(Order order) {
        synchronized (this) {
            note = "";
        }
        synchronized (orders) {
            orders.add(order);
        }
    }

    private synchronized void pressed(boolean yes) {
        pressed = yes;
    }

    synchronized Map<String, Object> state(Map<String, Choice> choices) {
        looked = System.currentTimeMillis();
        Map<String, Object> state = new LinkedHashMap<>(Map.of("now", now, "shown", shown, "points", List.copyOf(points), "pressed", pressed, "computer", computer, "speed", speed, "note", note));
        if (failure != null) {
            state.put("failure", failure);
        }
        if (revealed) {
            Choice hidden = choices.get(secret.id());
            state.put("secret", Map.of("id", secret.id(), "name", hidden.name(), "cause", hidden.cause()));
        }
        return state;
    }

    boolean closed() {
        return closed;
    }

    @Override
    public void close() {
        closed = true;
    }
}
