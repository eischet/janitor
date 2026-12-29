// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.api.types.functions.tree;

import com.eischet.janitor.api.scopes.Location;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * A name that is not a parameter, e.g. a variable the function captured, or a global.
 * Its value comes from {@link JInspectableFunction#evaluate}.
 */
public non-sealed class NameNode implements ExpressionNode {
    private final @Nullable Location location;
    private final @NotNull String name;

    /**
     * @param location where
     * @param name the name
     */
    public NameNode(final @Nullable Location location, final @NotNull String name) {
        this.location = location;
        this.name = name;
    }

    /**
     * @return where
     */
    @Override
    public @Nullable Location getLocation() {
        return location;
    }

    /**
     * @return the name
     */
    public @NotNull String getName() {
        return name;
    }
}
