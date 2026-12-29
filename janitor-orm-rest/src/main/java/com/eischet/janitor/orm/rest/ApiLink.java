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
 * The records of a join table, seen from one of the two entities that they connect (see {@link RestLink}): {@code /users/{id}/groups} lists
 * the join records of a user, {@code /users/{id}/groups/{groupId}} is the one that connects it to a group.
 */
public class ApiLink implements ApiFields {
    private final @NotNull String path;
    private final @NotNull ApiEntity parent;
    private final @NotNull ApiEntity other;
    private final @NotNull String className;
    private final @NotNull DispatchTable<?> table;
    private final @NotNull List<ApiField> fields;
    private final @NotNull String fromField;
    private final @NotNull String toField;
    private final @NotNull String fromColumn;
    private final @NotNull String toColumn;
    private final @NotNull Set<RestOperation> operations;

    /**
     * @param path the path below the parent, e.g. "groups"
     * @param parent the entity that the links belong to
     * @param other the entity at the other end of the links
     * @param className the simple name of the join record class, which names the schema in the API description
     * @param table the dispatch table of the join records
     * @param fields the properties of the join records that the API exposes; the two references are read-only, since the path says what they are
     * @param fromField the name of the property that refers to the parent
     * @param toField the name of the property that refers to the other entity
     * @param fromColumn the column of the reference to the parent
     * @param toColumn the column of the reference to the other entity
     * @param operations the operations that the API offers: listing and getting always, {@link RestOperation#CREATE} (PUT) and {@link RestOperation#DELETE} if the join table allows them; only listing if its primary key has more than the two columns
     */
    public ApiLink(final @NotNull String path,
                   final @NotNull ApiEntity parent,
                   final @NotNull ApiEntity other,
                   final @NotNull String className,
                   final @NotNull DispatchTable<?> table,
                   final @NotNull List<ApiField> fields,
                   final @NotNull String fromField,
                   final @NotNull String toField,
                   final @NotNull String fromColumn,
                   final @NotNull String toColumn,
                   final @NotNull Set<RestOperation> operations) {
        this.path = path;
        this.parent = parent;
        this.other = other;
        this.className = className;
        this.table = table;
        this.fields = fields;
        this.fromField = fromField;
        this.toField = toField;
        this.fromColumn = fromColumn;
        this.toColumn = toColumn;
        this.operations = operations;
    }

    /**
     * @return the path below the parent, e.g. "groups"
     */
    public @NotNull String getPath() {
        return path;
    }

    /**
     * @return the entity that the links belong to
     */
    public @NotNull ApiEntity getParent() {
        return parent;
    }

    /**
     * @return the entity at the other end of the links
     */
    public @NotNull ApiEntity getOther() {
        return other;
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
     * @return the properties of the join records that the API exposes; the two references are read-only, since the path says what they are
     */
    public @NotNull List<ApiField> getFields() {
        return fields;
    }

    /**
     * @return the name of the property that refers to the parent
     */
    public @NotNull String getFromField() {
        return fromField;
    }

    /**
     * @return the name of the property that refers to the other entity
     */
    public @NotNull String getToField() {
        return toField;
    }

    /**
     * @return the column of the reference to the parent
     */
    public @NotNull String getFromColumn() {
        return fromColumn;
    }

    /**
     * @return the column of the reference to the other entity
     */
    public @NotNull String getToColumn() {
        return toColumn;
    }

    /**
     * @return the operations that the API offers: listing and getting always, {@link RestOperation#CREATE} (PUT) and {@link RestOperation#DELETE} if the join table allows them; only listing if its primary key has more than the two columns
     */
    public @NotNull Set<RestOperation> getOperations() {
        return operations;
    }

    /**
     * @param operation an operation
     * @return true if the API offers it for this link
     */
    public boolean allows(final @NotNull RestOperation operation) {
        return operations.contains(operation);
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
        if (!(other instanceof ApiLink that)) {
            return false;
        }
        return Objects.equals(path, that.path)
                && Objects.equals(parent, that.parent)
                && Objects.equals(other, that.other)
                && Objects.equals(className, that.className)
                && Objects.equals(table, that.table)
                && Objects.equals(fields, that.fields)
                && Objects.equals(fromField, that.fromField)
                && Objects.equals(toField, that.toField)
                && Objects.equals(fromColumn, that.fromColumn)
                && Objects.equals(toColumn, that.toColumn)
                && Objects.equals(operations, that.operations);
    }

    @Override
    public int hashCode() {
        return Objects.hash(path, parent, other, className, table, fields, fromField, toField, fromColumn, toColumn, operations);
    }

    @Override
    public String toString() {
        return "ApiLink[path=" + path + ", parent=" + parent + ", other=" + other + ", className=" + className + ", table=" + table + ", fields=" + fields + ", fromField=" + fromField + ", toField=" + toField + ", fromColumn=" + fromColumn + ", toColumn=" + toColumn + ", operations=" + operations + "]";
    }
}
