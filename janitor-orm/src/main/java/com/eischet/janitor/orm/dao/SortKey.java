// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.orm.dao;

import org.jetbrains.annotations.NotNull;
import java.util.Objects;

/**
 * One criterion of a sort order for {@link FilterQuery#orderBy(String)}: the name of an entity <b>field</b> (not a column; the DAO maps it and
 * rejects unknown names), and the direction.
 */
public class SortKey {
    private final @NotNull String field;
    private final boolean descending;

    /**
     * @param field the name of the field
     * @param descending true to sort from high to low
     */
    public SortKey(final @NotNull String field, final boolean descending) {
        this.field = field;
        this.descending = descending;
    }

    /**
     * @return the name of the field
     */
    public @NotNull String getField() {
        return field;
    }

    /**
     * @return true to sort from high to low
     */
    public boolean isDescending() {
        return descending;
    }

    @Override
    public boolean equals(final Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof SortKey that)) {
            return false;
        }
        return Objects.equals(field, that.field) && descending == that.descending;
    }

    @Override
    public int hashCode() {
        return Objects.hash(field, descending);
    }

    @Override
    public String toString() {
        return "SortKey[field=" + field + ", descending=" + descending + "]";
    }
}
