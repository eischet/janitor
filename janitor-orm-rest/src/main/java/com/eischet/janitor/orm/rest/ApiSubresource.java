// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.orm.rest;

import org.jetbrains.annotations.NotNull;
import java.util.Objects;

/**
 * The entities of one type that belong to an entity of another type, through a reference property (see {@link RestMetaData#SUB_PATH}):
 * {@code /folders/{id}/docs} lists the docs whose {@code folder} is the folder with that id. Individual docs are not addressed through the
 * parent; they stay at {@code /docs/{id}}.
 */
public class ApiSubresource {
    private final @NotNull String path;
    private final @NotNull ApiEntity parent;
    private final @NotNull ApiEntity child;
    private final @NotNull ApiField field;

    /**
     * @param path the path below the parent, e.g. "docs"
     * @param parent the entity that the path is below
     * @param child the entities that are listed (and created) there
     * @param field the property of the child that points to the parent: a reference, or the id of the parent as a number
     */
    public ApiSubresource(final @NotNull String path,
                          final @NotNull ApiEntity parent,
                          final @NotNull ApiEntity child,
                          final @NotNull ApiField field) {
        this.path = path;
        this.parent = parent;
        this.child = child;
        this.field = field;
    }

    /**
     * @return the path below the parent, e.g. "docs"
     */
    public @NotNull String getPath() {
        return path;
    }

    /**
     * @return the entity that the path is below
     */
    public @NotNull ApiEntity getParent() {
        return parent;
    }

    /**
     * @return the entities that are listed (and created) there
     */
    public @NotNull ApiEntity getChild() {
        return child;
    }

    /**
     * @return the property of the child that points to the parent: a reference, or the id of the parent as a number
     */
    public @NotNull ApiField getField() {
        return field;
    }

    @Override
    public boolean equals(final Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof ApiSubresource that)) {
            return false;
        }
        return Objects.equals(path, that.path)
                && Objects.equals(parent, that.parent)
                && Objects.equals(child, that.child)
                && Objects.equals(field, that.field);
    }

    @Override
    public int hashCode() {
        return Objects.hash(path, parent, child, field);
    }

    @Override
    public String toString() {
        return "ApiSubresource[path=" + path + ", parent=" + parent + ", child=" + child + ", field=" + field + "]";
    }
}
