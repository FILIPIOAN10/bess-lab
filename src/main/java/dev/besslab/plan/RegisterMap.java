package dev.besslab.plan;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Where each value of a device is, worked out from the official files of SunSpec. A device starts at 40000 with the letters
 * "SunS"; then the models follow without a gap, and 65535 marks the end.
 */
public final class RegisterMap {

    public static final int START = 40_000;
    /** The models of each device. The first one holds the name and the serial number. */
    public static final Map<String, List<Integer>> DEVICES = Map.of("BMS", List.of(1, 802, 803), "PCS", List.of(1, 701, 704, 714, 715), "METER", List.of(1, 203));

    /** {@code scaleAt} is the address of the scale factor, or null. */
    public record Register(int address, int size, String type, boolean writable, Integer scaleAt) {}

    private record Raw(int address, Map<String, Object> point) {}

    private final Map<String, Register> registers = new LinkedHashMap<>();
    private final int end;

    private RegisterMap(String device) {
        int next = START + 2;
        for (int model : DEVICES.get(device)) {
            Map<String, Raw> raw = new LinkedHashMap<>();
            next = walk(read(model), "", next, raw);
            raw.forEach((name, one) -> {
                String scale = String.valueOf(one.point().get("sf"));
                registers.put(model + "." + name, new Register(one.address(), size(one.point()), (String) one.point().get("type"),
                        "RW".equals(one.point().get("access")), raw.containsKey(scale) ? raw.get(scale).address() : null));
            });
        }
        end = next;
    }

    private static final Map<String, RegisterMap> READY = new java.util.concurrent.ConcurrentHashMap<>();

    public static RegisterMap of(String device) {
        return READY.computeIfAbsent(device, RegisterMap::new);
    }

    public Register get(int model, String point) {
        Register register = registers.get(model + "." + point);
        if (register == null) {
            throw new IllegalArgumentException("SunSpec model " + model + " has no point " + point);
        }
        return register;
    }

    public Map<String, Register> all() {
        return Collections.unmodifiableMap(registers);
    }

    public String nameAt(int address) {
        return registers.entrySet().stream().filter(one -> one.getValue().address() == address).findFirst().orElseThrow().getKey();
    }

    /** Where the end mark is. */
    public int end() {
        return end;
    }

    /** One battery string and one DC port, so every group is there once. */
    private static int walk(Map<String, Object> group, String prefix, int next, Map<String, Raw> found) {
        for (Map<String, Object> point : list(group, "points")) {
            found.put(prefix + point.get("name"), new Raw(next, point));
            next += size(point);
        }
        for (Map<String, Object> inner : list(group, "groups")) {
            next = walk(inner, inner.get("name").equals("string") ? "" : inner.get("name") + ".", next, found);
        }
        return next;
    }

    private static int size(Map<String, Object> point) {
        return ((Double) point.get("size")).intValue();
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> list(Map<String, Object> group, String name) {
        return (List<Map<String, Object>>) group.getOrDefault(name, List.of());
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> read(int model) {
        return (Map<String, Object>) ((Map<String, Object>) Json.read(Table.text("sunspec/model_" + model + ".json"))).get("group");
    }
}
