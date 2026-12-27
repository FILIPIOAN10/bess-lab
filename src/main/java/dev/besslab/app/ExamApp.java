package dev.besslab.app;

import com.digitalpetri.modbus.Modbus;
import com.digitalpetri.modbus.tcp.Netty;
import dev.besslab.check.Commissioning.Problem;
import dev.besslab.plan.Table;
import dev.besslab.score.HiddenCase;
import dev.besslab.score.Marker;
import dev.besslab.score.Marker.Mark;
import dev.besslab.score.Marker.Marked;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** The exam: faults are hidden in a mixed order, the test program works, and only then the answers are opened. */
public final class ExamApp {

    /** Fixed, so that everybody gets the same exam. */
    private static final long SEED = 2026;
    private static final int AT_ONCE = Math.clamp(Runtime.getRuntime().availableProcessors() / 2, 1, 8);

    private record Done(HiddenCase secret, List<Problem> problems, Marked marked) {}

    private ExamApp() {}

    public static void main(String[] args) throws Exception {
        PrintStream out = new PrintStream(System.out, true, StandardCharsets.UTF_8);
        String round = args.length == 0 ? "examen" : args[0];
        Files.createDirectories(Path.of("work"));
        try {
            switch (round) {
                case "examen" -> exam(out);
                case "mici" -> small(out);
                case "sanatoase" -> healthy(out);
                default -> out.println("Alege: examen, mici sau sanatoase");
            }
        } finally {
            Netty.releaseSharedResources();
            Modbus.releaseSharedResources();
        }
    }

    private static void exam(PrintStream out) throws Exception {
        Map<String, String> names = Stream.concat(Table.read("answers/defects.csv").stream(), Table.read("answers/healthy.csv").stream())
                .collect(Collectors.toMap(row -> row.get("id"), row -> row.get("name")));
        List<String> ids = new ArrayList<>(names.keySet().stream().sorted().toList());
        Collections.shuffle(ids, new Random(SEED));
        List<HiddenCase> cases = new ArrayList<>();
        ids.forEach(id -> cases.add(new HiddenCase(id, Double.NaN, SEED + cases.size())));
        List<Done> done = run(cases);

        StringBuilder text = new StringBuilder("| Caz | Ce a spus programul | Ce era ascuns | Notă |\n|---|---|---|---|\n");
        for (int i = 0; i < done.size(); i++) {
            Done one = done.get(i);
            text.append("| %d | %s | %s %s | %s%s |\n".formatted(i + 1, said(one.problems), one.secret.id(), names.get(one.secret.id()), one.marked.mark().romanian,
                    one.marked.extra().isEmpty() || one.marked.mark() == Mark.FALSE_ALARM ? "" : "; în plus " + places(one.marked.extra())));
        }
        long extra = done.stream().filter(one -> one.secret.id().startsWith("D") && !one.marked.extra().isEmpty()).count();
        text.append("\nDefecte: %d găsite cu cauza corectă, %d văzute cu altă cauză, %d scăpate, din 12. Instalații sănătoase: %d alarme false din 4. Cazuri cu probleme inventate pe lângă defect: %d.\n"
                .formatted(count(done, Mark.FOUND), count(done, Mark.WRONG_PLACE), count(done, Mark.MISSED), count(done, Mark.FALSE_ALARM), extra));
        write(out, "examen", text);
    }

    /** The same faults, but smaller and smaller, until the program does not see them. */
    private static void small(PrintStream out) throws Exception {
        List<HiddenCase> cases = new ArrayList<>();
        List<Map<String, String>> rows = Table.read("answers/sizes.csv");
        for (Map<String, String> row : rows) {
            for (String size : row.get("sizes").split(" ")) {
                cases.add(new HiddenCase(row.get("id"), Double.parseDouble(size), SEED + 100 + cases.size()));
            }
        }
        List<Done> done = run(cases);
        StringBuilder text = new StringBuilder("| Defect | Mărime | Notă | Ce a spus programul |\n|---|---|---|---|\n");
        for (Done one : done) {
            Map<String, String> row = rows.stream().filter(each -> each.get("id").equals(one.secret.id())).findFirst().orElseThrow();
            text.append("| %s %s | %s %s | %s | %s |\n".formatted(one.secret.id(), row.get("meaning"), number(one.secret.size()), row.get("unit"), one.marked.mark().romanian, said(one.problems)));
        }
        text.append("\nDin %d defecte mici: %d găsite, %d văzute cu altă cauză, %d scăpate.\n"
                .formatted(done.size(), count(done, Mark.FOUND), count(done, Mark.WRONG_PLACE), count(done, Mark.MISSED)));
        write(out, "mici", text);
    }

    private static void healthy(PrintStream out) throws Exception {
        List<HiddenCase> cases = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            cases.add(new HiddenCase("S0" + i % 5, Double.NaN, SEED + 200 + i));
        }
        List<Done> done = run(cases);
        StringBuilder text = new StringBuilder("Instalații sănătoase: %d. Alarme false: %d.\n".formatted(done.size(), count(done, Mark.FALSE_ALARM)));
        done.stream().filter(one -> one.marked.mark() == Mark.FALSE_ALARM).forEach(one -> text.append("\n- ").append(one.secret).append(": ").append(said(one.problems)));
        write(out, "sanatoase", text);
    }

    private static List<Done> run(List<HiddenCase> cases) throws Exception {
        List<List<Problem>> answers = new ArrayList<>();
        try (ExecutorService pool = Executors.newFixedThreadPool(AT_ONCE)) {
            List<Future<List<Problem>>> running = cases.stream().map(one -> pool.submit(() -> one.examine().problems())).toList();
            for (Future<List<Problem>> one : running) {
                answers.add(one.get());
            }
        }
        // All work is done. Only now it is compared with the key.
        List<Done> done = new ArrayList<>();
        for (int i = 0; i < cases.size(); i++) {
            done.add(new Done(cases.get(i), answers.get(i), Marker.mark(cases.get(i).id(), answers.get(i))));
        }
        return done;
    }

    private static long count(List<Done> done, Mark mark) {
        return done.stream().filter(one -> one.marked.mark() == mark).count();
    }

    private static String said(List<Problem> problems) {
        return problems.isEmpty() ? "nicio problemă" : problems.stream().map(one -> "**" + one.where() + "** " + one.text()).collect(Collectors.joining("<br>"));
    }

    private static String places(List<Problem> problems) {
        return problems.stream().map(Problem::where).collect(Collectors.joining(" "));
    }

    private static String number(double value) {
        return (value == Math.rint(value) ? String.format(Locale.ROOT, "%.0f", value) : String.valueOf(value)).replace('.', ',');
    }

    private static void write(PrintStream out, String name, StringBuilder text) throws Exception {
        Path file = Path.of("work/" + name + ".md");
        Files.writeString(file, text);
        out.println(text + "\nScris în " + file.toString().replace('\\', '/'));
    }
}
