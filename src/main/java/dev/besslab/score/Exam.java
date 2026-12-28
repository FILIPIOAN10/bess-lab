package dev.besslab.score;

import dev.besslab.check.Commissioning.Problem;
import dev.besslab.plan.Table;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.Stream;

/** Many sites, one after the other or a few at once. The answers are opened only when all work is done. */
public final class Exam {

    /** Fixed, so that everybody gets the same exam. */
    public static final long SEED = 2026;
    private static final int AT_ONCE = Math.clamp(Runtime.getRuntime().availableProcessors() / 2, 1, 8);

    public record Done(HiddenCase secret, List<Problem> problems, Marker.Marked marked) {}

    /** Hears when the work on a case begins and when its answer is ready. */
    public interface Progress {
        void at(int index, boolean ready);
    }

    private Exam() {}

    /** The 12 faults and the 4 healthy sites, mixed. */
    public static List<HiddenCase> cases() {
        List<String> ids = new ArrayList<>(Stream.concat(Table.read("answers/defects.csv").stream(), Table.read("answers/healthy.csv").stream())
                .map(row -> row.get("id")).sorted().toList());
        Collections.shuffle(ids, new Random(SEED));
        List<HiddenCase> cases = new ArrayList<>();
        ids.forEach(id -> cases.add(new HiddenCase(id, Double.NaN, SEED + cases.size())));
        return cases;
    }

    public static List<Done> run(List<HiddenCase> cases, Progress progress) throws Exception {
        List<List<Problem>> answers = new ArrayList<>();
        ExecutorService pool = Executors.newFixedThreadPool(AT_ONCE, work -> {
            Thread thread = new Thread(work, "exam");
            thread.setDaemon(true);
            return thread;
        });
        try {
            List<Future<List<Problem>>> running = new ArrayList<>();
            for (int i = 0; i < cases.size(); i++) {
                int index = i;
                running.add(pool.submit(() -> {
                    progress.at(index, false);
                    List<Problem> problems = cases.get(index).examine().problems();
                    progress.at(index, true);
                    return problems;
                }));
            }
            for (Future<List<Problem>> one : running) {
                answers.add(one.get());
            }
        } finally {
            pool.shutdownNow();
        }
        // All work is done. Only now it is compared with the key.
        List<Done> done = new ArrayList<>();
        for (int i = 0; i < cases.size(); i++) {
            done.add(new Done(cases.get(i), answers.get(i), Marker.mark(cases.get(i).id(), answers.get(i))));
        }
        return done;
    }
}
