package dev.besslab.plan;

import com.fasterxml.jackson.dataformat.csv.CsvMapper;
import com.fasterxml.jackson.dataformat.csv.CsvSchema;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

/** The files with a semicolon between the values. */
final class Table {

    private Table() {}

    static List<Map<String, String>> read(String file) {
        CsvSchema schema = CsvSchema.emptySchema().withHeader().withColumnSeparator(';').withoutQuoteChar();
        try (var rows = new CsvMapper().readerForMapOf(String.class).with(schema).<Map<String, String>>readValues(Path.of(file).toFile())) {
            return rows.readAll();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
