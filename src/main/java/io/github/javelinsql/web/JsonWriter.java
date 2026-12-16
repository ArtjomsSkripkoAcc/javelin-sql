package io.github.javelinsql.web;

import java.util.Arrays;
import java.util.Map;

/**
 * Minimal JSON serializer for plain Java values.
 *
 * <p>Supported values:
 * <ul>
 *     <li>{@code null} - {@code null}</li>
 *     <li>{@link String}, {@link Character}, {@link Enum} - escaped JSON string</li>
 *     <li>{@link Boolean} - {@code true}/{@code false}</li>
 *     <li>{@link Number} - JSON number; non-finite doubles/floats become {@code null}</li>
 *     <li>{@link Map} - JSON object; keys are converted with {@link String#valueOf(Object)}</li>
 *     <li>{@link Iterable} and {@code Object[]} - JSON array</li>
 * </ul>
 *
 * <p>Strings escape quotes, backslashes, all control characters and U+2028/U+2029, so output is safe to embed in
 * JavaScript as well.
 */
final class JsonWriter {

    private static final char[] HEX = "0123456789abcdef".toCharArray();

    private JsonWriter() {
    }

    /**
     * @param value value to serialize
     * @return JSON text
     * @throws IllegalArgumentException for unsupported value types
     */
    static String toJson(Object value) {
        var out = new StringBuilder();
        write(out, value);
        return out.toString();
    }

    private static void write(StringBuilder out, Object value) {
        switch (value) {
            case null -> out.append("null");
            case String s -> writeString(out, s);
            case Character c -> writeString(out, c.toString());
            case Enum<?> e -> writeString(out, e.name());
            case Boolean b -> out.append(b);
            case Double d -> writeFloating(out, d);
            case Float f -> writeFloating(out, f.doubleValue());
            case Number n -> out.append(n);
            case Map<?, ?> map -> writeObject(out, map);
            case Iterable<?> iterable -> writeArray(out, iterable);
            case Object[] array -> writeArray(out, Arrays.asList(array));
            default -> throw new IllegalArgumentException("Unsupported JSON value type: " + value.getClass().getName());
        }
    }

    private static void writeFloating(StringBuilder out, double d) {
        if (Double.isFinite(d)) {
            out.append(d);
        } else {
            out.append("null");
        }
    }

    private static void writeObject(StringBuilder out, Map<?, ?> map) {
        out.append('{');
        boolean first = true;
        for (var entry : map.entrySet()) {
            if (!first) {
                out.append(',');
            }
            first = false;
            writeString(out, String.valueOf(entry.getKey()));
            out.append(':');
            write(out, entry.getValue());
        }
        out.append('}');
    }

    private static void writeArray(StringBuilder out, Iterable<?> values) {
        out.append('[');
        boolean first = true;
        for (var value : values) {
            if (!first) {
                out.append(',');
            }
            first = false;
            write(out, value);
        }
        out.append(']');
    }

    private static void writeString(StringBuilder out, String s) {
        out.append('"');
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"' -> out.append("\\\"");
                case '\\' -> out.append("\\\\");
                case '\n' -> out.append("\\n");
                case '\r' -> out.append("\\r");
                case '\t' -> out.append("\\t");
                case '\b' -> out.append("\\b");
                case '\f' -> out.append("\\f");
                default -> {
                    if (c < 0x20 || c == '\u2028' || c == '\u2029') {
                        out.append("\\u").append(HEX[(c >> 12) & 0xF]).append(HEX[(c >> 8) & 0xF])
                                .append(HEX[(c >> 4) & 0xF]).append(HEX[c & 0xF]);
                    } else {
                        out.append(c);
                    }
                }
            }
        }
        out.append('"');
    }
}
