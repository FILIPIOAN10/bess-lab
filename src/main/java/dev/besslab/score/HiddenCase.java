package dev.besslab.score;

import dev.besslab.check.Commissioning;
import dev.besslab.ems.Ems;
import dev.besslab.modbus.Ports;
import dev.besslab.modbus.SiteServer;
import dev.besslab.sim.Battery;
import dev.besslab.sim.Fault;
import dev.besslab.sim.SimTools;
import dev.besslab.sim.Site;
import java.util.Random;
import java.util.function.Consumer;

/**
 * One site with a secret. It builds the site, hides the fault in it and lets the test program work. The program gets only the
 * connections and the instruments.
 *
 * @param id D01 to D12, S01 to S04, or S00 for a usual healthy site
 * @param size how big the fault is; NaN means as in the list of faults
 */
public record HiddenCase(String id, double size, long seed) {

    public Commissioning.Report examine() throws Exception {
        return examine(site -> { }, what -> { });
    }

    /** @param watch sees the site after each second; @param progress hears what is being done now */
    public Commissioning.Report examine(Consumer<Site> watch, Consumer<String> progress) throws Exception {
        Site site = site();
        int[] ports = {Ports.free(), Ports.free(), Ports.free()};
        try (SiteServer server = new SiteServer(site, ports[0], ports[1], ports[2], seed)) {
            hide(site, server);
            try (Ems ems = new Ems("127.0.0.1", ports[0], ports[1], ports[2])) {
                return test(site, server, ems, watch, progress);
            }
        }
    }

    /** The same work, but the test program reaches the registers without a network. For the web page. */
    public Commissioning.Report examineWithoutNetwork(Consumer<Site> watch, Consumer<String> progress) throws Exception {
        Site site = site();
        SiteServer server = new SiteServer(site, seed);
        hide(site, server);
        return test(site, server, new Ems(server), watch, progress);
    }

    private Commissioning.Report test(Site site, SiteServer server, Ems ems, Consumer<Site> watch, Consumer<String> progress) {
        SimTools person = new SimTools(site, seed + 1);
        return Commissioning.run(ems, person, person, () -> {
            server.step(1);
            watch.accept(site);
        }, progress);
    }

    /** A new site for this case. The fault is not in it yet. */
    public Site site() {
        Random random = new Random(seed);
        double ambient = switch (id) {
            case "S01" -> 5;
            case "S02" -> 38;
            default -> 15 + random.nextInt(16);
        };
        Battery battery = new Battery(40 + random.nextInt(41), ambient);
        if (id.equals("S04")) {
            battery.withCell(random.nextInt(240), 0.97).withCell(random.nextInt(240), 0.98);
        }
        Site site = new Site(battery, ambient);
        if (id.equals("S03")) {
            site.gridVolt(415);
        }
        return site;
    }

    public void hide(Site site, SiteServer server) {
        switch (id) {
            case "D01" -> server.currentTransformer(-1);
            case "D02" -> server.announceScale("P06", 0);
            case "D03" -> server.currentTransformer(0.5);
            case "D04" -> {
                double[] last = {Double.NaN};
                server.makeWrong("B01", soc -> last[0] = Double.isNaN(last[0]) ? soc : last[0]);
            }
            case "D05" -> {
                double amps = or(4);
                server.makeWrong("B03", right -> right + amps);
                server.makeWrong("B04", right -> right + amps * site.cabinet().battery().volt());
            }
            case "D06" -> site.inject(Fault.POWER_LIMIT, or(Fault.POWER_LIMIT.usual));
            case "D07" -> site.inject(Fault.IGNORES_SILENCE);
            case "D08" -> site.inject(Fault.IGNORES_LIMITS);
            case "D09" -> site.inject(Fault.BUTTON_WIRE_MISSING);
            case "D10" -> site.inject(Fault.WEAK_CELL, Double.isNaN(size) ? Fault.WEAK_CELL.usual : size / 100);
            case "D11" -> site.inject(Fault.FAN_OFF, or(Fault.FAN_OFF.usual));
            case "D12" -> site.inject(Fault.LOOSE_CABLE, Double.isNaN(size) ? Fault.LOOSE_CABLE.usual : size / 1000);
            default -> {
                if (!id.startsWith("S")) {
                    throw new IllegalArgumentException("No such case: " + id);
                }
            }
        }
    }

    private double or(double usual) {
        return Double.isNaN(size) ? usual : size;
    }
}
