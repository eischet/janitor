// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.orm.rest;

import com.eischet.janitor.orm.entity.OrmEntity;
import com.eischet.janitor.orm.meta.EntityDispatchTable;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Set;
import java.util.Objects;

/**
 * An entity as it appears in the API.
 */
public class ApiEntity implements ApiFields {
    private final @NotNull String className;
    private final @NotNull String path;
    private final @NotNull EntityDispatchTable<? extends OrmEntity, ?> table;
    private final @NotNull List<ApiField> fields;
    private final @NotNull String idField;
    private final @Nullable String keyField;
    private final @Nullable String versionField;
    private final @Nullable String modifiedField;
    private final int maxPageSize;
    private final @Nullable String defaultSort;
    private final @NotNull Set<RestOperation> operations;

    /**
     * @param className the simple name of the entity class, which names the schema in the API description
     * @param path the path of the entity, e.g. "articles"
     * @param table the dispatch table of the entity
     * @param fields the properties that the API exposes
     * @param idField the name of the property that holds the id
     * @param keyField the name of the property that holds the key, or null if the entity has no key
     * @param versionField the name of the property that holds the version, or null if the entity is not versioned
     * @param modifiedField the name of the property that holds the modification date, or null if there is none
     * @param maxPageSize the largest page size that clients may ask for
     * @param defaultSort the default sort order, as in {@link RestMetaData#DEFAULT_SORT}, or null for none
     * @param operations the operations that the API offers for this entity
     */
    public ApiEntity(final @NotNull String className,
                     final @NotNull String path,
                     final @NotNull EntityDispatchTable<? extends OrmEntity, ?> table,
                     final @NotNull List<ApiField> fields,
                     final @NotNull String idField,
                     final @Nullable String keyField,
                     final @Nullable String versionField,
                     final @Nullable String modifiedField,
                     final int maxPageSize,
                     final @Nullable String defaultSort,
                     final @NotNull Set<RestOperation> operations) {
        this.className = className;
        this.path = path;
        this.table = table;
        this.fields = fields;
        this.idField = idField;
        this.keyField = keyField;
        this.versionField = versionField;
        this.modifiedField = modifiedField;
        this.maxPageSize = maxPageSize;
        this.defaultSort = defaultSort;
        this.operations = operations;
    }

    /**
     * @return the simple name of the entity class, which names the schema in the API description
     */
    public @NotNull String getClassName() {
        return className;
    }

    /**
     * @return the path of the entity, e.g. "articles"
     */
    public @NotNull String getPath() {
        return path;
    }

    /**
     * @return the dispatch table of the entity
     */
    public @NotNull EntityDispatchTable<? extends OrmEntity, ?> getTable() {
        return table;
    }

    /**
     * @return the properties that the API exposes
     */
    public @NotNull List<ApiField> getFields() {
        return fields;
    }

    /**
     * @return the name of the property that holds the id
     */
    public @NotNull String getIdField() {
        return idField;
    }

    /**
     * @return the name of the property that holds the key, or null if the entity has no key
     */
    public @Nullable String getKeyField() {
        return keyField;
    }

    /**
     * @return the name of the property that holds the version, or null if the entity is not versioned
     */
    public @Nullable String getVersionField() {
        return versionField;
    }

    /**
     * @return the name of the property that holds the modification date, or null if there is none
     */
    public @Nullable String getModifiedField() {
        return modifiedField;
    }

    /**
     * @return the largest page size that clients may ask for
     */
    public int getMaxPageSize() {
        return maxPageSize;
    }

    /**
     * @return the default sort order, as in {@link RestMetaData#DEFAULT_SORT}, or null for none
     */
    public @Nullable String getDefaultSort() {
        return defaultSort;
    }

    /**
     * @return the operations that the API offers for this entity
     */
    public @NotNull Set<RestOperation> getOperations() {
        return operations;
    }

    /**
     * @param operation an operation
     * @return true if the API offers it for this entity
     */
    public boolean allows(final @NotNull RestOperation operation) {
        return operations.contains(operation);
    }

    /** @return true if changing and deleting needs an {@code If-Match} header, see {@link RestMetaData#REQUIRE_IF_MATCH}; only versioned entities can */
    public boolean requiresIfMatch() {
        return versionField != null && Boolean.TRUE.equals(table.getMetaData(RestMetaData.REQUIRE_IF_MATCH));
    }

    /** @return true if entities can be looked up by key */
    public boolean hasKey() {
        return keyField != null;
    }

    /**
     * @param name the name of a property
     * @return the property, or null if the API does not expose such a property
     */
    public @Nullable ApiField field(final @NotNull String name) {
        for (final ApiField field : fields) {
            if (field.getName().equals(name)) {
                return field;
            }
        }
        return null;
    }

    @Override
    public boolean equals(final Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof ApiEntity that)) {
            return false;
        }
        return Objects.equals(className, that.className)
                && Objects.equals(path, that.path)
                && Objects.equals(table, that.table)
                && Objects.equals(fields, that.fields)
                && Objects.equals(idField, that.idField)
                && Objects.equals(keyField, that.keyField)
                && Objects.equals(versionField, that.versionField)
                && Objects.equals(modifiedField, that.modifiedField)
                && maxPageSize == that.maxPageSize
                && Objects.equals(defaultSort, that.defaultSort)
                && Objects.equals(operations, that.operations);
    }

    @Override
    public int hashCode() {
        return Objects.hash(className, path, table, fields, idField, keyField, versionField, modifiedField, maxPageSize, defaultSort, operations);
    }

    @Override
    public String toString() {
        return "ApiEntity[className=" + className + ", path=" + path + ", table=" + table + ", fields=" + fields + ", idField=" + idField + ", keyField=" + keyField + ", versionField=" + versionField + ", modifiedField=" + modifiedField + ", maxPageSize=" + maxPageSize + ", defaultSort=" + defaultSort + ", operations=" + operations + "]";
    }
}
