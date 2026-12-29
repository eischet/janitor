// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.orm.dao;

import com.eischet.janitor.api.Janitor;
import com.eischet.janitor.api.types.JanitorObject;
import com.eischet.janitor.api.types.dispatch.AttributeLookupHandler;
import com.eischet.janitor.api.types.dispatch.DispatchTable;
import com.eischet.janitor.orm.JanitorOrm;
import com.eischet.janitor.orm.sql.ColumnTypeHint;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;

/**
 * Everything a DAO needs to know to read or write one column of an entity, looked up once when the DAO is constructed instead of from the
 * meta-data of the dispatch table for every column of every row.
 *
 * @param <T>           the type of the entity
 */
public class ColumnMapping<T extends JanitorObject> {
    private final @NotNull String column;
    private final @NotNull String field;
    private final @NotNull ColumnTypeHint type;
    private final @Nullable String referenceType;
    private final @Nullable Boolean hostNullable;
    private final @NotNull AttributeLookupHandler<T> handler;
    private final @Nullable Long nullReferenceId;

    /**
     * @param column the name of the column
     * @param field the name of the entity's field that is mapped to the column
     * @param type the type of the column
     * @param referenceType the class name of the referenced entity if the column holds a foreign key, otherwise null
     * @param hostNullable whether the field accepts null values, if specified
     * @param handler looks up the field's property on an entity
     * @param nullReferenceId for a reference column: the id that stands for "no reference" in the database, or null if that is NULL, see {@link JanitorOrm.MetaData#NULL_REFERENCE_ID}; always null for other columns
     */
    public ColumnMapping(final @NotNull String column,
                         final @NotNull String field,
                         final @NotNull ColumnTypeHint type,
                         final @Nullable String referenceType,
                         final @Nullable Boolean hostNullable,
                         final @NotNull AttributeLookupHandler<T> handler,
                         final @Nullable Long nullReferenceId) {
        this.column = column;
        this.field = field;
        this.type = type;
        this.referenceType = referenceType;
        this.hostNullable = hostNullable;
        this.handler = handler;
        this.nullReferenceId = nullReferenceId;
    }

    /**
     * @return the name of the column
     */
    public @NotNull String getColumn() {
        return column;
    }

    /**
     * @return the name of the entity's field that is mapped to the column
     */
    public @NotNull String getField() {
        return field;
    }

    /**
     * @return the type of the column
     */
    public @NotNull ColumnTypeHint getType() {
        return type;
    }

    /**
     * @return the class name of the referenced entity if the column holds a foreign key, otherwise null
     */
    public @Nullable String getReferenceType() {
        return referenceType;
    }

    /**
     * @return whether the field accepts null values, if specified
     */
    public @Nullable Boolean getHostNullable() {
        return hostNullable;
    }

    /**
     * @return looks up the field's property on an entity
     */
    public @NotNull AttributeLookupHandler<T> getHandler() {
        return handler;
    }

    /**
     * @return for a reference column: the id that stands for "no reference" in the database, or null if that is NULL, see {@link JanitorOrm.MetaData#NULL_REFERENCE_ID}; always null for other columns
     */
    public @Nullable Long getNullReferenceId() {
        return nullReferenceId;
    }

    /**
     * Creates a mapping that writes NULL for a reference to nothing.
     */
    public ColumnMapping(final @NotNull String column,
                         final @NotNull String field,
                         final @NotNull ColumnTypeHint type,
                         final @Nullable String referenceType,
                         final @Nullable Boolean hostNullable,
                         final @NotNull AttributeLookupHandler<T> handler) {
        this(column, field, type, referenceType, hostNullable, handler, null);
    }

    /**
     * @return true if the column holds the id of another entity
     */
    public boolean isReference() {
        return referenceType != null && type == ColumnTypeHint.INT;
    }

    /**
     * Collects the mapping of a column from the meta-data of the dispatch table.
     * @param table  the dispatch table of the entity
     * @param field  the name of the field
     * @param column the name of the column that the field is mapped to
     * @return the mapping
     * @throws NullPointerException if the field has no property, or no column type, which is a configuration error that is better reported early
     */
    public static <T extends JanitorObject> @NotNull ColumnMapping<T> of(final @NotNull DispatchTable<T> table, final @NotNull String field, final @NotNull String column) {
        return of(table, field, column, null);
    }

    /**
     * Like {@link #of(DispatchTable, String, String)}, with a default for the id that stands for "no reference".
     * @param defaultNullReferenceId used for reference columns that do not declare {@link JanitorOrm.MetaData#NULL_REFERENCE_ID}
     *                               themselves, usually {@link OrmDaoCollection#getNullReferenceId()}; null means NULL
     */
    public static <T extends JanitorObject> @NotNull ColumnMapping<T> of(final @NotNull DispatchTable<T> table,
                                                                         final @NotNull String field,
                                                                         final @NotNull String column,
                                                                         final @Nullable Long defaultNullReferenceId) {
        final @Nullable String referenceType = table.getMetaData(field, Janitor.MetaData.REF);
        final @Nullable Long declared = table.getMetaData(field, JanitorOrm.MetaData.NULL_REFERENCE_ID);
        return new ColumnMapping<>(
                column,
                field,
                Objects.requireNonNull(table.getMetaData(field, JanitorOrm.MetaData.COLUMN_TYPE), "no column type hint for field '" + field + "' / column '" + column + "'"),
                referenceType,
                table.getMetaData(field, Janitor.MetaData.HOST_NULLABLE),
                Objects.requireNonNull(table.get(field), "no property for field '" + field + "' / column '" + column + "'"),
                referenceType == null ? null : declared != null ? declared : defaultNullReferenceId);
    }

    @Override
    public boolean equals(final Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof ColumnMapping<?> that)) {
            return false;
        }
        return Objects.equals(column, that.column)
                && Objects.equals(field, that.field)
                && Objects.equals(type, that.type)
                && Objects.equals(referenceType, that.referenceType)
                && Objects.equals(hostNullable, that.hostNullable)
                && Objects.equals(handler, that.handler)
                && Objects.equals(nullReferenceId, that.nullReferenceId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(column, field, type, referenceType, hostNullable, handler, nullReferenceId);
    }

    @Override
    public String toString() {
        return "ColumnMapping[column=" + column + ", field=" + field + ", type=" + type + ", referenceType=" + referenceType + ", hostNullable=" + hostNullable + ", handler=" + handler + ", nullReferenceId=" + nullReferenceId + "]";
    }
}
