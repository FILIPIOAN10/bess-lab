package dev.besslab.plan;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** The small reader and writer must agree with the well-known library. */
class JsonTest {

    private static final ObjectMapper LIBRARY = new ObjectMapper();

    @ParameterizedTest
    @ValueSource(ints = {1, 203, 701, 704, 714, 715, 802, 803})
    void theSunSpecFilesAreReadAsTheLibraryReadsThem(int model) throws Exception {
        String text = Table.text("sunspec/model_" + model + ".json");
        assertThat(asDoubles(LIBRARY.readValue(text, Object.class))).isEqualTo(Json.read(text));
    }

    private static Object asDoubles(Object value) {
        return switch (value) {
            case Map<?, ?> map -> {
                Map<Object, Object> copy = new LinkedHashMap<>();
                map.forEach((name, one) -> copy.put(name, asDoubles(one)));
                yield copy;
            }
            case List<?> list -> list.stream().map(JsonTest::asDoubles).toList();
            case Number number -> number.doubleValue();
            case null, default -> value;
        };
    }

    @Test
    void whatIsWrittenComesBack() throws Exception {
        Map<String, Object> all = new LinkedHashMap<>();
        all.put("text", "ș \"a\" \\ \n\u0001 </script>");
        all.put("list", Arrays.asList(1.5, true, null, List.of(), Map.of()));
        String text = Json.write(all);
        assertThat(Json.read(text)).isEqualTo(all);
        assertThat(LIBRARY.readValue(text, Map.class)).isEqualTo(all);
        assertThat(Json.write(Double.NaN)).isEqualTo("null");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "{", "[1", "{\"a\" 1}", "[1] 2", "nimic", "[1 2]"})
    void whatIsNotJsonIsRefused(String text) {
        assertThatThrownBy(() -> Json.read(text)).isInstanceOf(IllegalArgumentException.class);
    }
}
