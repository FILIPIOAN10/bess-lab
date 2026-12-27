package dev.besslab.app;

import com.digitalpetri.modbus.Modbus;
import com.digitalpetri.modbus.tcp.Netty;
import dev.besslab.check.Finding;
import dev.besslab.check.SignalTest;
import dev.besslab.ems.Ems;
import dev.besslab.modbus.SiteServer;
import dev.besslab.plan.Signal;
import dev.besslab.sim.Battery;
import dev.besslab.sim.SimTools;
import dev.besslab.sim.Site;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

/** Runs the signal test. With arguments you break signals yourself first, for example: M01 semn P06 scara. */
public final class SignalApp {

    private static final String HELP = "Scrie perechi: un semnal si o greseala. Greseli: semn, scara, jumatate, decalaj, inghetat, lipsa. Exemplu: M01 semn P06 scara";

    private SignalApp() {}

    public static void main(String[] args) throws Exception {
        PrintStream out = new PrintStream(System.out, true, StandardCharsets.UTF_8);
        if (args.length % 2 != 0) {
            out.println(HELP);
            return;
        }
        Site site = new Site(new Battery(60, 25), 25);
        SignalTest.Result result;
        try (SiteServer server = new SiteServer(site, 5021, 5022, 5023, 1)) {
            for (int i = 0; i < args.length; i += 2) {
                breakSignal(server, args[i].toUpperCase(Locale.ROOT), args[i + 1]);
            }
            try (Ems ems = new Ems("127.0.0.1", 5021, 5022, 5023)) {
                result = new SignalTest(ems, new SimTools(site, 2), () -> server.step(1)).run();
            }
        } catch (IllegalArgumentException e) {
            out.println(e.getMessage() + "\n" + HELP);
            return;
        } finally {
            Netty.releaseSharedResources();
            Modbus.releaseSharedResources();
        }

        String report = report(result);
        Files.createDirectories(Path.of("work"));
        Files.writeString(Path.of("work/semnale.md"), report);
        out.println(summary(result));
        result.wrong().forEach(one -> out.println("  " + one.signal() + "  " + Signal.byId(one.signal()).meaning() + "\n       " + one.kind().romanian + ": " + one.text()
                + " (măsurat " + number(one.measured()) + ", arătat " + number(one.shown()) + (SignalTest.onlyChange(one.signal()) ? ", schimbare de la început)" : ")")));
        result.notes().stream().distinct().forEach(note -> out.println("  Observație: " + note));
        out.println("Lista întreagă: work/semnale.md");
    }

    private static void breakSignal(SiteServer server, String id, String how) {
        Signal signal = Signal.all().stream().filter(one -> one.id().equals(id)).findFirst().orElseThrow(() -> new IllegalArgumentException("Nu exista semnalul " + id));
        switch (how) {
            case "semn" -> server.makeWrong(id, value -> -value);
            case "jumatate" -> server.makeWrong(id, value -> value / 2);
            case "decalaj" -> server.makeWrong(id, value -> value + 5 * (signal.tolerance() == null ? 1 : signal.tolerance()));
            case "lipsa" -> server.makeWrong(id, value -> Double.NaN);
            case "inghetat" -> {
                double[] first = {Double.NaN};
                server.makeWrong(id, value -> first[0] = Double.isNaN(first[0]) ? value : first[0]);
            }
            case "scara" -> {
                if (signal.scale() == null) {
                    throw new IllegalArgumentException(id + " nu are scara");
                }
                server.announceScale(id, signal.scale() + 1);
            }
            default -> throw new IllegalArgumentException("Nu stiu greseala " + how);
        }
    }

    private static String summary(SignalTest.Result result) {
        long fine = result.findings().stream().filter(one -> one.kind() == Finding.Kind.OK).count();
        long later = result.findings().stream().filter(one -> one.kind() == Finding.Kind.LATER).count();
        long not = result.findings().stream().filter(one -> one.kind() == Finding.Kind.NOT_TESTED).count();
        return "Din %d semnale: în regulă %d, greșite %d, netestate %d, comenzi pentru testele de funcționare %d".formatted(result.findings().size(), fine, result.wrong().size(), not, later);
    }

    private static String report(SignalTest.Result result) {
        StringBuilder text = new StringBuilder("# Testul semnalelor\n\n" + summary(result) + ".\n\n| Semnal | Ce este | Măsurat | Arătat | Rezultat |\n|---|---|---|---|---|\n");
        for (Finding one : result.findings()) {
            text.append("| %s | %s | %s | %s | %s |\n".formatted(one.signal(), Signal.byId(one.signal()).meaning() + (SignalTest.onlyChange(one.signal()) ? " (schimbarea de la început)" : ""), number(one.measured()), number(one.shown()),
                    one.wrong() ? "**" + one.kind().romanian + "**: " + one.text() : one.kind().romanian + (one.text().isEmpty() ? "" : ": " + one.text())));
        }
        result.notes().stream().distinct().forEach(note -> text.append("\n- ").append(note));
        return text.append("\nValorile sunt din momentul în care diferența a fost cea mai mare.\n").toString();
    }

    private static String number(double value) {
        return Double.isNaN(value) ? "–" : String.format(Locale.ROOT, Math.abs(value) < 10 ? "%.3f" : "%.1f", value).replace('.', ',');
    }
}
