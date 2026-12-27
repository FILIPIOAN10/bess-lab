package dev.besslab.app;

import com.digitalpetri.modbus.Modbus;
import com.digitalpetri.modbus.tcp.Netty;
import dev.besslab.check.Check;
import dev.besslab.check.FunctionTest;
import dev.besslab.ems.Ems;
import dev.besslab.modbus.SiteServer;
import dev.besslab.sim.Battery;
import dev.besslab.sim.Fault;
import dev.besslab.sim.SimTools;
import dev.besslab.sim.Site;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** Runs the function tests. With an argument you first choose a fault, for example WEAK_CELL. */
public final class FunctionApp {

    private FunctionApp() {}

    public static void main(String[] args) throws Exception {
        PrintStream out = new PrintStream(System.out, true, StandardCharsets.UTF_8);
        Site site = new Site(new Battery(60, 25), 25);
        try {
            for (String fault : args) {
                site.inject(Fault.valueOf(fault));
            }
        } catch (IllegalArgumentException e) {
            out.println("Defecte pe care le poți alege:");
            for (Fault fault : Fault.values()) {
                out.println("  " + fault + ": " + fault.romanian);
            }
            return;
        }

        List<Check> checks;
        try (SiteServer server = new SiteServer(site, 5021, 5022, 5023, 1); Ems ems = new Ems("127.0.0.1", 5021, 5022, 5023)) {
            SimTools person = new SimTools(site, 2);
            checks = new FunctionTest(ems, person, person, () -> server.step(1)).run();
        } finally {
            Netty.releaseSharedResources();
            Modbus.releaseSharedResources();
        }

        StringBuilder report = new StringBuilder("# Testele de funcționare\n\n| Test | Ce trebuie | Ce am măsurat | Rezultat |\n|---|---|---|---|\n");
        for (Check one : checks) {
            out.println("%s  %-28s %-9s %s".formatted(one.id(), one.name(), one.status().romanian, one.measured()));
            if (one.status() != Check.Status.PASSED) {
                out.println("        verifică: " + one.lookAt());
            }
            report.append("| %s %s | %s | %s | %s |\n".formatted(one.id(), one.name(), one.expected(), one.measured(),
                    one.status() == Check.Status.PASSED ? one.status().romanian : "**" + one.status().romanian + "**; verifică: " + one.lookAt()));
        }
        Files.createDirectories(Path.of("work"));
        Files.writeString(Path.of("work/functionare.md"), report);
        out.println("Raportul: work/functionare.md");
    }
}
