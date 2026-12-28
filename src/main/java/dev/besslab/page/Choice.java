package dev.besslab.page;

import dev.besslab.plan.Json;
import dev.besslab.plan.Table;
import dev.besslab.score.HiddenCase;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** Something that can be hidden in the site. */
record Choice(String group, String name, String cause) implements Json.Fields {

    static final String SURPRISE = "surpriza";
    static final String HEALTHY = "S00";

    static Map<String, Choice> all() {
        Map<String, Choice> all = new LinkedHashMap<>();
        all.put(HEALTHY, new Choice("", "Nimic: instalația este sănătoasă", ""));
        Table.read("answers/healthy.csv").forEach(row -> all.put(row.get("id"), new Choice("Sănătoase", row.get("name"), row.get("why"))));
        Table.read("answers/defects.csv").forEach(row -> all.put(row.get("id"), new Choice(row.get("group"), row.get("name"), row.get("cause"))));
        return all;
    }

    /** What somebody wants to hide, or nothing after a wrong wish. */
    static HiddenCase hidden(String wish, Map<String, Choice> all, Random random) {
        List<String> ids = all.keySet().stream().filter(id -> id.startsWith("D") || id.equals(HEALTHY)).toList();
        String id = SURPRISE.equals(wish) ? ids.get(random.nextInt(ids.size())) : wish;
        return ids.contains(id) ? new HiddenCase(id, Double.NaN, random.nextInt(1_000_000)) : null;
    }

    @Override
    public Map<String, Object> fields() {
        return Map.of("group", group, "name", name, "cause", cause);
    }
}
