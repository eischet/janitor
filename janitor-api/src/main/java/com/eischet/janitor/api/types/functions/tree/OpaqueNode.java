// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.api.types.functions.tree;

import com.eischet.janitor.api.scopes.Location;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Any other kind of expression, e.g. {@code today}, a ternary, or an index expression. Its parts are not available.
 */
public non-sealed class OpaqueNode implements ExpressionNode {
    private final @Nullable Location location;
    private final @NotNull String kind;
    private final boolean mayUseParameters;

    /**
     * @param location where
     * @param kind a description of the expression, for error messages, e.g. "TodayLiteral"
     * @param mayUseParameters false if it is known not to use the parameters, so that {@link JInspectableFunction#evaluate} can compute it
     */
    public OpaqueNode(final @Nullable Location location, final @NotNull String kind, final boolean mayUseParameters) {
        this.location = location;
        this.kind = kind;
        this.mayUseParameters = mayUseParameters;
    }

    /**
     * @return where
     */
    @Override
    public @Nullable Location getLocation() {
        return location;
    }

    /**
     * @return a description of the expression, for error messages, e.g. "TodayLiteral"
     */
    public @NotNull String getKind() {
        return kind;
    }

    /**
     * @return false if it is known not to use the parameters, so that {@link JInspectableFunction#evaluate} can compute it
     */
    public boolean mayUseParameters() {
        return mayUseParameters;
    }
}
