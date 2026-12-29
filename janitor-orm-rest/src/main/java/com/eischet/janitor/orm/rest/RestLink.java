// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.orm.rest;

import org.jetbrains.annotations.NotNull;
import java.util.Objects;

/**
 * One direction in which the records of a join table are exposed: below an entity (the one that {@code fromField} refers to) at {@code path},
 * as the records that connect it to other entities (the ones that {@code toField} refers to).
 */
public class RestLink {
    private final @NotNull String fromField;
    private final @NotNull String path;
    private final @NotNull String toField;

    /**
     * @param fromField the name of the property of the join records that refers to the entity that the links belong to
     * @param path the path below that entity, e.g. {@code "groups"} for {@code /users/{id}/groups}
     * @param toField the name of the property of the join records that refers to the entity at the other end
     */
    public RestLink(final @NotNull String fromField, final @NotNull String path, final @NotNull String toField) {
        this.fromField = fromField;
        this.path = path;
        this.toField = toField;
    }

    /**
     * @return the name of the property of the join records that refers to the entity that the links belong to
     */
    public @NotNull String getFromField() {
        return fromField;
    }

    /**
     * @return the path below that entity, e.g. {@code "groups"} for {@code /users/{id}/groups}
     */
    public @NotNull String getPath() {
        return path;
    }

    /**
     * @return the name of the property of the join records that refers to the entity at the other end
     */
    public @NotNull String getToField() {
        return toField;
    }

    @Override
    public boolean equals(final Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof RestLink that)) {
            return false;
        }
        return Objects.equals(fromField, that.fromField) && Objects.equals(path, that.path) && Objects.equals(toField, that.toField);
    }

    @Override
    public int hashCode() {
        return Objects.hash(fromField, path, toField);
    }

    @Override
    public String toString() {
        return "RestLink[fromField=" + fromField + ", path=" + path + ", toField=" + toField + "]";
    }
}
