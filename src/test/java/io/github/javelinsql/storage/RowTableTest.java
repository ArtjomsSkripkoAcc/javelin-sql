package io.github.javelinsql.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class RowTableTest {

    private final RowTable table = new RowTable("t", Schema.of(
            new ColumnDef("id", ColumnType.LONG),
            new ColumnDef("name", ColumnType.STRING)));

    @Test
    void addRowStoresValuesIncludingNulls() {
        table.addRow(new Object[]{1L, "a"});
        table.addRow(new Object[]{2L, null});

        assertEquals(2, table.rowCount());
        assertEquals("a", table.getRows().get(0)[1]);
    }

    @Test
    void addRowRejectsWrongLength() {
        assertThrows(IllegalArgumentException.class, () -> table.addRow(new Object[]{1L}));
    }

    @Test
    void addRowRejectsWrongType() {
        assertThrows(IllegalArgumentException.class, () -> table.addRow(new Object[]{1, "a"}));
    }

    @Test
    void getRowsIsUnmodifiable() {
        assertThrows(UnsupportedOperationException.class, () -> table.getRows().add(new Object[]{1L, "a"}));
    }
}
