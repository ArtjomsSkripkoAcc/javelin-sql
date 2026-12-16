package io.github.javelinsql.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class SchemaTest {

    private final Schema schema = Schema.of(
            new ColumnDef("id", ColumnType.LONG),
            new ColumnDef("Region", ColumnType.STRING));

    @Test
    void getColumnIndexIsCaseInsensitive() {
        assertEquals(0, schema.getColumnIndex("ID"));
        assertEquals(1, schema.getColumnIndex("region"));
        assertEquals(ColumnType.STRING, schema.getColumn("REGION").type());
    }

    @Test
    void unknownColumnThrows() {
        assertThrows(IllegalArgumentException.class, () -> schema.getColumnIndex("missing"));
        assertThrows(IllegalArgumentException.class, () -> schema.getColumn("missing"));
    }

    @Test
    void duplicateColumnNamesRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> Schema.of(new ColumnDef("a", ColumnType.INT), new ColumnDef("A", ColumnType.INT)));
    }
}
