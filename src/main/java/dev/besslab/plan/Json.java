package dev.besslab.plan;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Just enough JSON for the files of SunSpec and for the web page, where the usual libraries do not run. */
public final class Json {

    /** Something that is written as an object with these names. */
    public interface Fields {
        Map<String, Object> fields();
    }

    private final String text;
    private int at;

    private Json(String text) {
        this.text = text;
    }

    /** @return maps, lists, strings, numbers as Double, Boolean or null */
    public static Object read(String text) {
        Json json = new Json(text);
        Object value = json.value();
        json.space();
        if (json.at != text.length()) {
            throw json.wrong();
        }
        return value;
    }

    /** The same kinds of values, and any Number. A number that is not finite becomes null. */
    public static String write(Object value) {
        StringBuilder out = new StringBuilder();
        write(value, out);
        return out.toString();
    }

    private Object value() {
        space();
        char first = peek();
        if (first == '{') {
            Map<String, Object> map = new LinkedHashMap<>();
            at++;
            for (space(); peek() != '}'; space()) {
                if (!map.isEmpty()) {
                    expect(',');
                    space();
                }
                String name = string();
                space();
                expect(':');
                map.put(name, value());
            }
            at++;
            return map;
        }
        if (first == '[') {
            List<Object> list = new ArrayList<>();
            at++;
            for (space(); peek() != ']'; space()) {
                if (!list.isEmpty()) {
                    expect(',');
                }
                list.add(value());
            }
            at++;
            return list;
        }
        if (first == '"') {
            return string();
        }
        int from = at;
        while (at < text.length() && ",]} \n\r\t".indexOf(text.charAt(at)) < 0) {
            at++;
        }
        String word = text.substring(from, at);
        return switch (word) {
            case "true" -> true;
            case "false" -> false;
            case "null" -> null;
            default -> Double.valueOf(word);
        };
    }

    private String string() {
        expect('"');
        StringBuilder out = new StringBuilder();
        while (peek() != '"') {
            char one = text.charAt(at++);
            if (one != '\\') {
                out.append(one);
                continue;
            }
            char escaped = text.charAt(at++);
            switch (escaped) {
                case 'n' -> out.append('\n');
                case 't' -> out.append('\t');
                case 'r' -> out.append('\r');
                case 'b' -> out.append('\b');
                case 'f' -> out.append('\f');
                case 'u' -> {
                    out.append((char) Integer.parseInt(text.substring(at, at + 4), 16));
                    at += 4;
                }
                default -> out.append(escaped);
            }
        }
        at++;
        return out.toString();
    }

    private void space() {
        while (at < text.length() && " \n\r\t".indexOf(text.charAt(at)) >= 0) {
            at++;
        }
    }

    private char peek() {
        if (at >= text.length()) {
            throw wrong();
        }
        return text.charAt(at);
    }

    private void expect(char one) {
        if (peek() != one) {
            throw wrong();
        }
        at++;
    }

    private IllegalArgumentException wrong() {
        return new IllegalArgumentException("Not JSON at " + at);
    }

    private static void write(Object value, StringBuilder out) {
        switch (value) {
            case null -> out.append("null");
            case Fields one -> write(one.fields(), out);
            case Map<?, ?> map -> {
                String between = "{";
                for (Map.Entry<?, ?> one : map.entrySet()) {
                    out.append(between);
                    write(String.valueOf(one.getKey()), out);
                    out.append(':');
                    write(one.getValue(), out);
                    between = ",";
                }
                out.append(map.isEmpty() ? "{}" : "}");
            }
            case List<?> list -> {
                String between = "[";
                for (Object one : list) {
                    out.append(between);
                    write(one, out);
                    between = ",";
                }
                out.append(list.isEmpty() ? "[]" : "]");
            }
            case Number number -> out.append(Double.isFinite(number.doubleValue()) ? number.toString() : "null");
            case Boolean yes -> out.append(yes.booleanValue());
            default -> {
                out.append('"');
                String text = value.toString();
                for (int i = 0; i < text.length(); i++) {
                    char one = text.charAt(i);
                    if (one == '"' || one == '\\') {
                        out.append('\\').append(one);
                    } else if (one < ' ') {
                        out.append("\\u00").append(Character.forDigit(one >> 4, 16)).append(Character.forDigit(one & 15, 16));
                    } else {
                        out.append(one);
                    }
                }
                out.append('"');
            }
        }
    }
}
