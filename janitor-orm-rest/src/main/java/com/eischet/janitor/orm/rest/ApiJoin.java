// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.orm.rest;

import com.eischet.janitor.api.types.dispatch.DispatchTable;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Set;
import java.util.Objects;

/**
 * The records of a join table at a path of their own (see {@link RestMetaData#JOIN_PATH}), e.g. {@code /person-items}: listed by any part of
 * their key ({@code GET /person-items?person=ann}), created or changed by posting a whole record ({@code POST /person-items}, a merge), and
 * deleted by naming their whole key ({@code DELETE /person-items?person=ann&item=pc1&reason=owner}). Unlike links ({@link ApiLink}), this works
 * for join tables whose key has more than two columns, e.g. a reason.
 */
public class ApiJoin implements ApiFields {
    private final @NotNull String path;
    private final @NotNull String className;
    private final @NotNull DispatchTable<?> table;
    private final @NotNull List<ApiField> fields;
    private final @NotNull List<String> keyFields;
    private final @NotNull Set<RestOperation> operations;

    /**
     * @param path the path, e.g. "person-items"
     * @param className the simple name of the join record class, which names the schema in the API description
     * @param table the dispatch table of the join records
     * @param fields the properties of the join records that the API exposes
     * @param keyFields the names of the properties that make up the primary key, in its order
     * @param operations the operations that the API offers: {@link RestOperation#LIST}, {@link RestOperation#CREATE} (a merge) and {@link RestOperation#DELETE}
     */
    public ApiJoin(final @NotNull String path,
                   final @NotNull String className,
                   final @NotNull DispatchTable<?> table,
                   final @NotNull List<ApiField> fields,
                   final @NotNull List<String> keyFields,
                   final @NotNull Set<RestOperation> operations) {
        this.path = path;
        this.className = className;
        this.table = table;
        this.fields = fields;
        this.keyFields = keyFields;
        this.operations = operations;
    }

    /**
     * @return the path, e.g. "person-items"
     */
    public @NotNull String getPath() {
        return path;
    }

    /**
     * @return the simple name of the join record class, which names the schema in the API description
     */
    public @NotNull String getClassName() {
        return className;
    }

    /**
     * @return the dispatch table of the join records
     */
    public @NotNull DispatchTable<?> getTable() {
        return table;
    }

    /**
     * @return the properties of the join records that the API exposes
     */
    public @NotNull List<ApiField> getFields() {
        return fields;
    }

    /**
     * @return the names of the properties that make up the primary key, in its order
     */
    public @NotNull List<String> getKeyFields() {
        return keyFields;
    }

    /**
     * @return the operations that the API offers: {@link RestOperation#LIST}, {@link RestOperation#CREATE} (a merge) and {@link RestOperation#DELETE}
     */
    public @NotNull Set<RestOperation> getOperations() {
        return operations;
    }

    /**
     * @param operation an operation
     * @return true if the API offers it for these join records
     */
    public boolean allows(final @NotNull RestOperation operation) {
        return operations.contains(operation);
    }

    @Override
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
        if (!(other instanceof ApiJoin that)) {
            return false;
        }
        return Objects.equals(path, that.path)
                && Objects.equals(className, that.className)
                && Objects.equals(table, that.table)
                && Objects.equals(fields, that.fields)
                && Objects.equals(keyFields, that.keyFields)
                && Objects.equals(operations, that.operations);
    }

    @Override
    public int hashCode() {
        return Objects.hash(path, className, table, fields, keyFields, operations);
    }

    @Override
    public String toString() {
        return "ApiJoin[path=" + path + ", className=" + className + ", table=" + table + ", fields=" + fields + ", keyFields=" + keyFields + ", operations=" + operations + "]";
    }
}
