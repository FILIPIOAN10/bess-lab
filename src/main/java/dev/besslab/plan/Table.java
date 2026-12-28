package dev.besslab.plan;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** The files of the project that travel with the program. The tables have a semicolon between the values and no quotes. */
public final class Table {

    private Table() {}

    public static List<Map<String, String>> read(String file) {
        List<String> lines = text(file).lines().filter(line -> !line.isEmpty()).toList();
        String[] names = lines.getFirst().split(";", -1);
        List<Map<String, String>> rows = new ArrayList<>();
        for (String line : lines.subList(1, lines.size())) {
            String[] values = line.split(";", -1);
            if (values.length != names.length) {
                throw new IllegalArgumentException(file + ": " + names.length + " values are needed in: " + line);
            }
            Map<String, String> row = new LinkedHashMap<>();
            for (int i = 0; i < names.length; i++) {
                row.put(names[i], values[i]);
            }
            rows.add(row);
        }
        return rows;
    }

    static String text(String file) {
        try (InputStream in = Table.class.getResourceAsStream("/" + file)) {
            if (in == null) {
                throw new IllegalArgumentException("No such file in the program: " + file);
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
