package dev.besslab.ems;

import com.digitalpetri.modbus.Modbus;
import com.digitalpetri.modbus.tcp.Netty;
import dev.besslab.modbus.SiteServer;
import dev.besslab.sim.Battery;
import dev.besslab.sim.Site;
import java.util.Locale;

/** Starts the simulated site and lets the EMS drive it over Modbus. The simulated seconds pass as fast as the computer can. */
public final class DemoApp {

    private static final String[] INVERTER = {"oprit", "?", "porneste", "merge", "?", "se opreste", "DEFECT"};

    private final Site site = new Site(new Battery(60, 25), 25);
    private int second;

    private DemoApp() {}

    public static void main(String[] args) throws Exception {
        new DemoApp().run();
        Netty.releaseSharedResources();
        Modbus.releaseSharedResources();
    }

    private void run() throws Exception {
        try (SiteServer server = new SiteServer(site, 5021, 5022, 5023, 1); Ems ems = new Ems("127.0.0.1", 5021, 5022, 5023)) {
            System.out.println("secunda | baterie    | invertor   | kW invertor | kW contor | nivel % | ce se intampla");
            pass(server, ems, 1, "totul este oprit");
            ems.power(50);
            pass(server, ems, 3, "EMS cere 50 kW; preincarcarea");
            pass(server, ems, 4, "contactoarele inchise, porneste invertorul");
            pass(server, ems, 10, "da 50 kW in retea");
            ems.power(-50);
            pass(server, ems, 4, "EMS cere incarcare; puterea trece in rampa");
            pass(server, ems, 6, "incarca cu 50 kW");
            ems.rest();
            pass(server, ems, 10, "oprire in ordine");
            ems.power(100);
            pass(server, ems, 20, "da 100 kW");
            site.pressButton();
            pass(server, ems, 2, "BUTONUL ROSU");
            System.out.println("EMS spune: " + ems.problem().replace("ă", "a"));
        }
    }

    private void pass(SiteServer server, Ems ems, int seconds, String what) {
        for (int i = 0; i < seconds; i++) {
            server.step(1);
            ems.tick();
            second++;
        }
        int battery = (int) ems.value("B10");
        System.out.printf(Locale.ROOT, "%7d | %-10s | %-10s | %11.1f | %9.1f | %7.1f | %s%n", second,
                battery == 1 ? "oprita" : battery == 2 ? "preincarca" : battery == 3 ? "conectata" : "DEFECT", INVERTER[(int) ems.value("P07")],
                ems.value("P01") / 1000, ems.value("M01") / 1000, ems.value("B01"), what);
    }
}
