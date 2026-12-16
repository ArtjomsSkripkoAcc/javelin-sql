package io.github.javelinsql.storage;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.io.StringReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CsvLoaderTest {

    private final CsvLoader loader = new CsvLoader();

    @Test
    void infersTypesAndParsesValues() {
        var table = load("""
                id,price,active,name
                1,9.5,true,apple
                2,10,FALSE,banana
                """);

        assertEquals(List.of(
                new ColumnDef("id", ColumnType.LONG),
                new ColumnDef("price", ColumnType.DOUBLE),
                new ColumnDef("active", ColumnType.BOOLEAN),
                new ColumnDef("name", ColumnType.STRING)), table.getSchema().columns());
        assertArrayEquals(new Object[]{1L, 9.5, true, "apple"}, table.getRows().get(0));
        assertArrayEquals(new Object[]{2L, 10.0, false, "banana"}, table.getRows().get(1));
    }

    @Test
    void mixedNumericAndTextFallsBackToString() {
        var table = load("code\n1\nA1\n");

        assertEquals(ColumnType.STRING, table.getSchema().getColumn("code").type());
        assertEquals("1", table.getRows().get(0)[0]);
    }

    @Test
    void emptyValuesBecomeNullAndAreIgnoredForInference() {
        var table = load("a,b,c\n,1,\n2,,\"\"\n");

        assertEquals(ColumnType.LONG, table.getSchema().getColumn("a").type());
        assertEquals(ColumnType.LONG, table.getSchema().getColumn("b").type());
        assertEquals(ColumnType.STRING, table.getSchema().getColumn("c").type());
        assertArrayEquals(new Object[]{null, 1L, null}, table.getRows().get(0));
        assertArrayEquals(new Object[]{2L, null, null}, table.getRows().get(1));
    }

    @Test
    void handlesQuotedFieldsWithDelimitersQuotesAndNewlines() {
        var table = load("id,text\r\n1,\"a, b\"\r\n2,\"say \"\"hi\"\"\"\r\n3,\"multi\nline\"\r\n");

        assertEquals(3, table.rowCount());
        assertEquals("a, b", table.getRows().get(0)[1]);
        assertEquals("say \"hi\"", table.getRows().get(1)[1]);
        assertEquals("multi\nline", table.getRows().get(2)[1]);
    }

    @Test
    void quotedNumbersAreStillInferredAsNumbers() {
        var table = load("n\n\"42\"\n");

        assertEquals(ColumnType.LONG, table.getSchema().getColumn("n").type());
        assertEquals(42L, table.getRows().getFirst()[0]);
    }

    @Test
    void skipsBlankLinesAndTrimsHeader() {
        var table = load(" id , name \n\n1,x\n\n");

        assertEquals(0, table.getSchema().getColumnIndex("id"));
        assertEquals(1, table.getSchema().getColumnIndex("name"));
        assertEquals(1, table.rowCount());
    }

    @Test
    void headerOnlyProducesEmptyStringColumns() {
        var table = load("a,b\n");

        assertEquals(0, table.rowCount());
        assertEquals(ColumnType.STRING, table.getSchema().getColumn("a").type());
    }

    @Test
    void valueOutsideSampleNotMatchingInferredTypeFails() {
        var smallSampleLoader = new CsvLoader(1);

        var ex = assertThrows(IllegalArgumentException.class,
                () -> smallSampleLoader.load("t", new StringReader("n\n1\nx\n")));
        assertEquals("Line 3, column 'n': value 'x' is not a valid LONG", ex.getMessage());
    }

    @Test
    void rejectsMalformedInput() {
        assertThrows(IllegalArgumentException.class, () -> load(""));
        assertThrows(IllegalArgumentException.class, () -> load("a,b\n1\n"));
        assertThrows(IllegalArgumentException.class, () -> load("a\n\"unterminated\n"));
        assertThrows(IllegalArgumentException.class, () -> load("a,\n1,2\n"));
    }

    @Test
    void numberTooLargeForLongInferredAsDouble() {
        var table = load("n\n99999999999999999999\n");

        assertEquals(ColumnType.DOUBLE, table.getSchema().getColumn("n").type());
    }

    @Test
    void loadsFromPathUsingFileNameAsTableName(@TempDir Path dir) throws IOException {
        var file = dir.resolve("orders.csv");
        Files.writeString(file, "id,region\n1,EU\n");

        var table = loader.load(file);

        assertEquals("orders", table.getTableName());
        assertArrayEquals(new Object[]{1L, "EU"}, table.getRows().getFirst());
    }

    private RowTable load(String csv) {
        return loader.load("t", new StringReader(csv));
    }
}
