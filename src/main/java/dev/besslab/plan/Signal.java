package dev.besslab.plan;

import java.util.List;

/** One value we read from a device, or one command we send to it. The numbers are null for states, alarms and counters. */
public record Signal(String id, String device, int model, String point, String unit, Integer scale, Double min, Double max, Double tolerance, boolean key,
                     String meaning) {

    public static List<Signal> all() {
        return Table.read("plant/signals.csv").stream().map(row -> new Signal(row.get("id"), row.get("device"), Integer.parseInt(row.get("model")), row.get("point"),
                row.get("unit"), row.get("scale").isEmpty() ? null : Integer.valueOf(row.get("scale")), number(row.get("min")), number(row.get("max")),
                number(row.get("tolerance")), row.get("key").equals("yes"), row.get("meaning"))).toList();
    }

    private static Double number(String text) {
        return text.isEmpty() ? null : Double.valueOf(text);
    }
}
