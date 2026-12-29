// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.orm.rest;

import com.eischet.janitor.orm.sql.ColumnTypeHint;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import java.util.Objects;

/**
 * One property of an entity as it appears in the API.
 */
public class ApiField {
    private final @NotNull String name;
    private final @NotNull String column;
    private final @NotNull ColumnTypeHint columnType;
    private final boolean nullable;
    private final boolean required;
    private final boolean readOnly;
    private final boolean filterable;
    private final boolean sortable;
    private final @Nullable Integer maxLength;
    private final @Nullable Integer precision;
    private final @Nullable Integer scale;
    private final @Nullable String referencedEntity;
    private final boolean referenceByKey;
    private final @Nullable String description;
    private final @Nullable String example;

    /**
     * @param name the name of the property, which is also its name in JSON and in filters
     * @param column the database column, empty if there is none ({@link RestOrm#computed})
     * @param columnType the type of the column
     * @param nullable whether the value can be null
     * @param required whether the value is always present in JSON written by the API
     * @param readOnly whether clients cannot set the value: ids, versions, modification dates and properties without a setter
     * @param filterable whether lists can be filtered by this property
     * @param sortable whether lists can be sorted by this property
     * @param maxLength the maximum length of a text, if known
     * @param precision the number of digits of a decimal, if known
     * @param scale the number of digits after the decimal point of a decimal, if known
     * @param referencedEntity the class name of the referenced entity if this is a reference, otherwise null
     * @param referenceByKey for references: true if the reference is the target's key, false if it is the target's id (targets without key)
     * @param description a description of the property, if known
     * @param example an example value as JSON text, if known
     */
    public ApiField(final @NotNull String name,
                    final @NotNull String column,
                    final @NotNull ColumnTypeHint columnType,
                    final boolean nullable,
                    final boolean required,
                    final boolean readOnly,
                    final boolean filterable,
                    final boolean sortable,
                    final @Nullable Integer maxLength,
                    final @Nullable Integer precision,
                    final @Nullable Integer scale,
                    final @Nullable String referencedEntity,
                    final boolean referenceByKey,
                    final @Nullable String description,
                    final @Nullable String example) {
        this.name = name;
        this.column = column;
        this.columnType = columnType;
        this.nullable = nullable;
        this.required = required;
        this.readOnly = readOnly;
        this.filterable = filterable;
        this.sortable = sortable;
        this.maxLength = maxLength;
        this.precision = precision;
        this.scale = scale;
        this.referencedEntity = referencedEntity;
        this.referenceByKey = referenceByKey;
        this.description = description;
        this.example = example;
    }

    /**
     * @return the name of the property, which is also its name in JSON and in filters
     */
    public @NotNull String getName() {
        return name;
    }

    /**
     * @return the database column, empty if there is none ({@link RestOrm#computed})
     */
    public @NotNull String getColumn() {
        return column;
    }

    /**
     * @return the type of the column
     */
    public @NotNull ColumnTypeHint getColumnType() {
        return columnType;
    }

    /**
     * @return whether the value can be null
     */
    public boolean isNullable() {
        return nullable;
    }

    /**
     * @return whether the value is always present in JSON written by the API
     */
    public boolean isRequired() {
        return required;
    }

    /**
     * @return whether clients cannot set the value: ids, versions, modification dates and properties without a setter
     */
    public boolean isReadOnly() {
        return readOnly;
    }

    /**
     * @return whether lists can be filtered by this property
     */
    public boolean isFilterable() {
        return filterable;
    }

    /**
     * @return whether lists can be sorted by this property
     */
    public boolean isSortable() {
        return sortable;
    }

    /**
     * @return the maximum length of a text, if known
     */
    public @Nullable Integer getMaxLength() {
        return maxLength;
    }

    /**
     * @return the number of digits of a decimal, if known
     */
    public @Nullable Integer getPrecision() {
        return precision;
    }

    /**
     * @return the number of digits after the decimal point of a decimal, if known
     */
    public @Nullable Integer getScale() {
        return scale;
    }

    /**
     * @return the class name of the referenced entity if this is a reference, otherwise null
     */
    public @Nullable String getReferencedEntity() {
        return referencedEntity;
    }

    /**
     * @return for references: true if the reference is the target's key, false if it is the target's id (targets without key)
     */
    public boolean isReferenceByKey() {
        return referenceByKey;
    }

    /**
     * @return a description of the property, if known
     */
    public @Nullable String getDescription() {
        return description;
    }

    /**
     * @return an example value as JSON text, if known
     */
    public @Nullable String getExample() {
        return example;
    }

    /** @return true if this property refers to another entity */
    public boolean isReference() {
        return referencedEntity != null;
    }

    /** @return the JSON schema type of the value: string, integer, number or boolean */
    public @NotNull String jsonType() {
        if (isReference()) {
            return referenceByKey ? "string" : "integer";
        }
        return switch (columnType) {
            case INT -> "integer";
            case DECIMAL -> "number";
            case BIT, BOOL_CHAR -> "boolean";
            case VARCHAR, NVARCHAR, CLOB, NCLOB, DATE, DATETIME -> "string";
        };
    }

    /** @return the JSON schema format of the value, or null if there is none */
    public @Nullable String jsonFormat() {
        if (isReference()) {
            return referenceByKey ? null : "int64";
        }
        return switch (columnType) {
            case INT -> "int64";
            case DATE -> "date";
            case DATETIME -> "date-time";
            default -> null;
        };
    }

    @Override
    public boolean equals(final Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof ApiField that)) {
            return false;
        }
        return Objects.equals(name, that.name)
                && Objects.equals(column, that.column)
                && Objects.equals(columnType, that.columnType)
                && nullable == that.nullable
                && required == that.required
                && readOnly == that.readOnly
                && filterable == that.filterable
                && sortable == that.sortable
                && Objects.equals(maxLength, that.maxLength)
                && Objects.equals(precision, that.precision)
                && Objects.equals(scale, that.scale)
                && Objects.equals(referencedEntity, that.referencedEntity)
                && referenceByKey == that.referenceByKey
                && Objects.equals(description, that.description)
                && Objects.equals(example, that.example);
    }

    @Override
    public int hashCode() {
        return Objects.hash(name, column, columnType, nullable, required, readOnly, filterable, sortable, maxLength, precision, scale, referencedEntity, referenceByKey, description, example);
    }

    @Override
    public String toString() {
        return "ApiField[name=" + name + ", column=" + column + ", columnType=" + columnType + ", nullable=" + nullable + ", required=" + required + ", readOnly=" + readOnly + ", filterable=" + filterable + ", sortable=" + sortable + ", maxLength=" + maxLength + ", precision=" + precision + ", scale=" + scale + ", referencedEntity=" + referencedEntity + ", referenceByKey=" + referenceByKey + ", description=" + description + ", example=" + example + "]";
    }
}
