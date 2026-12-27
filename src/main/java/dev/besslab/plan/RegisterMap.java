package dev.besslab.plan;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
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

    private record Raw(int address, JsonNode point) {}

    private final Map<String, Register> registers = new LinkedHashMap<>();
    private final int end;

    private RegisterMap(String device) {
        int next = START + 2;
        for (int model : DEVICES.get(device)) {
            Map<String, Raw> raw = new LinkedHashMap<>();
            next = walk(read(model), "", next, raw);
            raw.forEach((name, one) -> {
                String scale = one.point().path("sf").asText("");
                registers.put(model + "." + name, new Register(one.address(), one.point().get("size").asInt(), one.point().get("type").asText(),
                        one.point().path("access").asText("R").equals("RW"), raw.containsKey(scale) ? raw.get(scale).address() : null));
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
        return Map.copyOf(registers);
    }

    public String nameAt(int address) {
        return registers.entrySet().stream().filter(one -> one.getValue().address() == address).findFirst().orElseThrow().getKey();
    }

    /** Where the end mark is. */
    public int end() {
        return end;
    }

    /** One battery string and one DC port, so every group is there once. */
    private static int walk(JsonNode group, String prefix, int next, Map<String, Raw> found) {
        for (JsonNode point : group.path("points")) {
            found.put(prefix + point.get("name").asText(), new Raw(next, point));
            next += point.get("size").asInt();
        }
        for (JsonNode inner : group.path("groups")) {
            next = walk(inner, inner.get("name").asText().equals("string") ? "" : inner.get("name").asText() + ".", next, found);
        }
        return next;
    }

    private static JsonNode read(int model) {
        try {
            return new ObjectMapper().readTree(Path.of("sunspec/model_" + model + ".json").toFile()).get("group");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
