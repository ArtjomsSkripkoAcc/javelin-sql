package io.github.javelinsql.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;

import org.junit.jupiter.api.Test;

class JsonWriterTest {

    @Test
    void escapesStrings() {
        assertEquals("\"a\\\"b\\\\c\\n\\r\\t\\b\\f\\u0001\\u2028\"", JsonWriter.toJson("a\"b\\c\n\r\t\b\f\u0001\u2028"));
        assertEquals("\"</script>ä\"", JsonWriter.toJson("</script>ä"));
    }

    @Test
    void writesScalarsAndNonFiniteDoublesAsNull() {
        assertEquals("[null,true,42,1.5,null,null]",
                JsonWriter.toJson(Arrays.asList(null, true, 42L, 1.5, Double.NaN, Double.POSITIVE_INFINITY)));
    }

    @Test
    void writesNestedStructuresPreservingMapOrder() {
        var map = new LinkedHashMap<String, Object>();
        map.put("b", List.of(1, 2));
        map.put("a", new Object[]{"x", null});
        map.put("e", Thread.State.NEW);

        assertEquals("{\"b\":[1,2],\"a\":[\"x\",null],\"e\":\"NEW\"}", JsonWriter.toJson(map));
    }

    @Test
    void rejectsUnsupportedTypes() {
        assertThrows(IllegalArgumentException.class, () -> JsonWriter.toJson(new Object()));
    }
}
