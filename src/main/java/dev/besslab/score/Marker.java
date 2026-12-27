package dev.besslab.score;

import dev.besslab.check.Commissioning.Problem;
import dev.besslab.plan.Table;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** Compares what the test program said with answers/key.csv. The key was written before the first run. */
public final class Marker {

    public enum Mark {
        /** The program named the right place and the right kind of mistake. */
        FOUND("găsit"),
        /** It saw that something is wrong, but not what. */
        WRONG_PLACE("văzut, dar cauză greșită"),
        MISSED("scăpat"),
        /** Healthy, and it said so. */
        CLEAN("corect, sănătoasă"),
        FALSE_ALARM("alarmă falsă");

        public final String romanian;

        Mark(String romanian) {
            this.romanian = romanian;
        }
    }

    /** @param extra problems that this fault does not explain */
    public record Marked(Mark mark, List<Problem> extra) {}

    private static final Map<String, Map<String, String>> KEY = Table.read("answers/key.csv").stream().collect(Collectors.toMap(row -> row.get("id"), row -> row));

    private Marker() {}

    public static Marked mark(String id, List<Problem> problems) {
        if (id.startsWith("S")) {
            return new Marked(problems.isEmpty() ? Mark.CLEAN : Mark.FALSE_ALARM, problems);
        }
        String must = KEY.get(id).get("must");
        List<String> may = new ArrayList<>(Arrays.asList(KEY.get(id).get("may").split(" ")));
        may.add(must.split(":")[0]);
        boolean right = problems.stream().anyMatch(one -> must.equals(one.kind().isEmpty() ? one.where() : one.where() + ":" + one.kind()));
        return new Marked(right ? Mark.FOUND : problems.isEmpty() ? Mark.MISSED : Mark.WRONG_PLACE, problems.stream().filter(one -> !may.contains(one.where())).toList());
    }
}
