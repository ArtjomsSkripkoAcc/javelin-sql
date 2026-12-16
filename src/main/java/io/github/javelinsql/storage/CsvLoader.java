package io.github.javelinsql.storage;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Loads CSV data into a {@link RowTable}, inferring column types from the data.
 *
 * <p>Format rules:
 * <ul>
 *     <li>First record is the header with column names (surrounding whitespace is trimmed).</li>
 *     <li>Fields are comma-separated. A field may be enclosed in double quotes, in which case it may contain
 *     commas, line breaks and escaped quotes ({@code ""}).</li>
 *     <li>Both {@code \n} and {@code \r\n} line endings are supported. Blank lines are skipped.</li>
 *     <li>Empty fields (quoted or not) are loaded as {@code null}.</li>
 * </ul>
 *
 * <p>Type inference looks at up to {@code sampleSize} non-empty values of each column and picks the first type
 * that fits all of them, in order {@link ColumnType#BOOLEAN}, {@link ColumnType#LONG}, {@link ColumnType#DOUBLE},
 * falling back to {@link ColumnType#STRING}. Columns without any non-empty sampled value become STRING.
 */
public final class CsvLoader {

    /** Default number of non-empty values per column used for type inference. */
    public static final int DEFAULT_SAMPLE_SIZE = 100;

    private static final char DELIMITER = ',';
    private static final char QUOTE = '"';
    private static final Pattern LONG_PATTERN = Pattern.compile("[+-]?\\d+");
    private static final Pattern DOUBLE_PATTERN = Pattern.compile("[+-]?(\\d+\\.?\\d*|\\.\\d+)([eE][+-]?\\d+)?");

    private final int sampleSize;

    public CsvLoader() {
        this(DEFAULT_SAMPLE_SIZE);
    }

    /**
     * @param sampleSize max number of non-empty values per column inspected for type inference, positive
     */
    public CsvLoader(int sampleSize) {
        if (sampleSize <= 0) {
            throw new IllegalArgumentException("sampleSize must be positive");
        }
        this.sampleSize = sampleSize;
    }

    /**
     * Loads a UTF-8 CSV file. The table is named after the file name without extension.
     *
     * @param path CSV file
     * @return loaded table
     * @throws UncheckedIOException     on read failure
     * @throws IllegalArgumentException on malformed content
     */
    public RowTable load(Path path) {
        Objects.requireNonNull(path, "path");
        try (var reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            return load(tableNameOf(path), reader);
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to read CSV file " + path, e);
        }
    }

    /**
     * Loads CSV content from a reader. The reader is not closed.
     *
     * @param tableName name of resulting table
     * @param reader    CSV source
     * @return loaded table
     * @throws UncheckedIOException     on read failure
     * @throws IllegalArgumentException on malformed content
     */
    public RowTable load(String tableName, Reader reader) {
        Objects.requireNonNull(tableName, "tableName");
        Objects.requireNonNull(reader, "reader");
        try {
            var records = new CsvParser(reader).readAll();
            if (records.isEmpty()) {
                throw new IllegalArgumentException("CSV has no header row");
            }
            var header = records.getFirst();
            var dataRecords = records.subList(1, records.size());
            validateRecordLengths(header, dataRecords);

            var schema = inferSchema(header.fields(), dataRecords);
            var table = new RowTable(tableName, schema);
            for (var record : dataRecords) {
                table.addRow(convert(record, schema));
            }
            return table;
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to read CSV for table " + tableName, e);
        }
    }

    private static String tableNameOf(Path path) {
        var fileName = path.getFileName().toString();
        int dot = fileName.lastIndexOf('.');
        return dot > 0 ? fileName.substring(0, dot) : fileName;
    }

    private static void validateRecordLengths(CsvRecord header, List<CsvRecord> dataRecords) {
        int expected = header.fields().length;
        for (var record : dataRecords) {
            if (record.fields().length != expected) {
                throw new IllegalArgumentException("Line %d has %d fields, expected %d"
                        .formatted(record.line(), record.fields().length, expected));
            }
        }
    }

    private Schema inferSchema(String[] header, List<CsvRecord> dataRecords) {
        var columns = new ArrayList<ColumnDef>(header.length);
        for (int col = 0; col < header.length; col++) {
            var name = header[col] == null ? "" : header[col].trim();
            if (name.isEmpty()) {
                throw new IllegalArgumentException("Header column %d has no name".formatted(col + 1));
            }
            columns.add(new ColumnDef(name, inferType(dataRecords, col)));
        }
        return new Schema(columns);
    }

    private ColumnType inferType(List<CsvRecord> dataRecords, int col) {
        boolean allBoolean = true;
        boolean allLong = true;
        boolean allDouble = true;
        int sampled = 0;
        for (var record : dataRecords) {
            var value = record.fields()[col];
            if (value == null) {
                continue;
            }
            allBoolean &= isBoolean(value);
            allLong &= isLong(value);
            allDouble &= isDouble(value);
            if (++sampled >= sampleSize) {
                break;
            }
        }
        if (sampled == 0) {
            return ColumnType.STRING;
        }
        if (allBoolean) {
            return ColumnType.BOOLEAN;
        }
        if (allLong) {
            return ColumnType.LONG;
        }
        return allDouble ? ColumnType.DOUBLE : ColumnType.STRING;
    }

    private static boolean isBoolean(String value) {
        return value.equalsIgnoreCase("true") || value.equalsIgnoreCase("false");
    }

    private static boolean isLong(String value) {
        if (!LONG_PATTERN.matcher(value).matches()) {
            return false;
        }
        try {
            Long.parseLong(value);
            return true;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    private static boolean isDouble(String value) {
        return DOUBLE_PATTERN.matcher(value).matches();
    }

    private static Object[] convert(CsvRecord record, Schema schema) {
        var fields = record.fields();
        var row = new Object[fields.length];
        for (int col = 0; col < fields.length; col++) {
            var column = schema.columns().get(col);
            try {
                row[col] = parseValue(fields[col], column.type());
            } catch (IllegalArgumentException e) {
                throw new IllegalArgumentException("Line %d, column '%s': value '%s' is not a valid %s"
                        .formatted(record.line(), column.name(), fields[col], column.type()), e);
            }
        }
        return row;
    }

    private static Object parseValue(String value, ColumnType type) {
        if (value == null) {
            return null;
        }
        return switch (type) {
            case BOOLEAN -> {
                if (!isBoolean(value)) {
                    throw new IllegalArgumentException("Not a boolean");
                }
                yield Boolean.parseBoolean(value.toLowerCase(Locale.ROOT));
            }
            case LONG -> Long.parseLong(value);
            case INT -> Integer.parseInt(value);
            case DOUBLE -> {
                if (!isDouble(value)) {
                    throw new IllegalArgumentException("Not a decimal number");
                }
                yield Double.parseDouble(value);
            }
            case STRING -> value;
        };
    }

    /**
     * Parsed CSV record.
     *
     * @param line   1-based line number where record starts
     * @param fields field values; empty fields are {@code null}
     */
    private record CsvRecord(int line, String[] fields) {
    }

    /**
     * Streaming RFC 4180-style tokenizer.
     */
    private static final class CsvParser {

        private static final int EOF = -1;

        private final BufferedReader reader;
        private int line = 1;
        private int pushedBack = EOF - 1;

        CsvParser(Reader reader) {
            this.reader = reader instanceof BufferedReader br ? br : new BufferedReader(reader);
        }

        List<CsvRecord> readAll() throws IOException {
            var records = new ArrayList<CsvRecord>();
            CsvRecord record;
            while ((record = next()) != null) {
                records.add(record);
            }
            return records;
        }

        private CsvRecord next() throws IOException {
            int c;
            while ((c = read()) == '\n' || c == '\r') {
                consumeLineBreak(c);
            }
            if (c == EOF) {
                return null;
            }
            unread(c);

            int startLine = line;
            var fields = new ArrayList<String>();
            var field = new StringBuilder();
            boolean quoted = false;
            boolean wasQuoted = false;
            while (true) {
                c = read();
                if (quoted) {
                    if (c == EOF) {
                        throw new IllegalArgumentException("Unterminated quoted field starting at line " + startLine);
                    }
                    if (c == QUOTE) {
                        int nextChar = read();
                        if (nextChar == QUOTE) {
                            field.append(QUOTE);
                        } else {
                            quoted = false;
                            unread(nextChar);
                        }
                    } else {
                        if (c == '\n') {
                            line++;
                        }
                        field.append((char) c);
                    }
                } else if (c == QUOTE && field.isEmpty() && !wasQuoted) {
                    quoted = true;
                    wasQuoted = true;
                } else if (c == DELIMITER) {
                    fields.add(toValue(field));
                    field.setLength(0);
                    wasQuoted = false;
                } else if (c == '\n' || c == '\r' || c == EOF) {
                    fields.add(toValue(field));
                    if (c != EOF) {
                        consumeLineBreak(c);
                    }
                    return new CsvRecord(startLine, fields.toArray(String[]::new));
                } else {
                    field.append((char) c);
                }
            }
        }

        private void consumeLineBreak(int c) throws IOException {
            if (c == '\r') {
                int nextChar = read();
                if (nextChar != '\n') {
                    unread(nextChar);
                }
            }
            line++;
        }

        private static String toValue(StringBuilder field) {
            return field.isEmpty() ? null : field.toString();
        }

        private int read() throws IOException {
            if (pushedBack >= EOF) {
                int c = pushedBack;
                pushedBack = EOF - 1;
                return c;
            }
            return reader.read();
        }

        private void unread(int c) {
            pushedBack = c;
        }
    }
}
