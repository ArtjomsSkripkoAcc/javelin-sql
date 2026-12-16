package io.github.javelinsql.storage;

/**
 * Logical data types supported by the storage layer.
 *
 * <p>Each type maps to a single boxed Java class used to hold values in row storage:
 * <ul>
 *     <li>{@link #INT} - {@link Integer}</li>
 *     <li>{@link #LONG} - {@link Long}</li>
 *     <li>{@link #DOUBLE} - {@link Double}</li>
 *     <li>{@link #STRING} - {@link String}</li>
 *     <li>{@link #BOOLEAN} - {@link Boolean}</li>
 * </ul>
 */
public enum ColumnType {
    INT(Integer.class),
    LONG(Long.class),
    DOUBLE(Double.class),
    STRING(String.class),
    BOOLEAN(Boolean.class);

    private final Class<?> javaType;

    ColumnType(Class<?> javaType) {
        this.javaType = javaType;
    }

    /**
     * @return Java class used to represent values of this type
     */
    public Class<?> javaType() {
        return javaType;
    }

    /**
     * Checks whether a value can be stored in a column of this type. {@code null} is always accepted.
     *
     * @param value value to check
     * @return {@code true} if value is {@code null} or an instance of {@link #javaType()}
     */
    public boolean accepts(Object value) {
        return value == null || javaType.isInstance(value);
    }
}
