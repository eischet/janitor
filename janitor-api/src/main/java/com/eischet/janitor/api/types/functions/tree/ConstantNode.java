// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.api.types.functions.tree;

import com.eischet.janitor.api.scopes.Location;
import com.eischet.janitor.api.types.JanitorObject;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * A literal with a fixed value, e.g. a string, number, boolean, date or {@code null}.
 */
public non-sealed class ConstantNode implements ExpressionNode {
    private final @Nullable Location location;
    private final @NotNull JanitorObject value;

    /**
     * @param location where
     * @param value the value
     */
    public ConstantNode(final @Nullable Location location, final @NotNull JanitorObject value) {
        this.location = location;
        this.value = value;
    }

    /**
     * @return where
     */
    @Override
    public @Nullable Location getLocation() {
        return location;
    }

    /**
     * @return the value
     */
    public @NotNull JanitorObject getValue() {
        return value;
    }
}
