// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.api.types.functions.tree;

import com.eischet.janitor.api.scopes.Location;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * A reference to a parameter of the function, e.g. {@code item} in {@code item -> item.code == "FOO"}.
 */
public non-sealed class ParameterNode implements ExpressionNode {
    private final @Nullable Location location;
    private final @NotNull String name;
    private final int index;

    /**
     * @param location where
     * @param name the parameter's name
     * @param index the parameter's position, starting at 0
     */
    public ParameterNode(final @Nullable Location location, final @NotNull String name, final int index) {
        this.location = location;
        this.name = name;
        this.index = index;
    }

    /**
     * @return where
     */
    @Override
    public @Nullable Location getLocation() {
        return location;
    }

    /**
     * @return the parameter's name
     */
    public @NotNull String getName() {
        return name;
    }

    /**
     * @return the parameter's position, starting at 0
     */
    public int getIndex() {
        return index;
    }
}
