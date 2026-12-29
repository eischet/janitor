// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.api.types.functions.tree;

import com.eischet.janitor.api.scopes.Location;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * A logical negation, e.g. {@code not a} or {@code !a}.
 */
public non-sealed class NotNode implements ExpressionNode {
    private final @Nullable Location location;
    private final @NotNull ExpressionNode operand;

    /**
     * @param location where
     * @param operand the negated expression
     */
    public NotNode(final @Nullable Location location, final @NotNull ExpressionNode operand) {
        this.location = location;
        this.operand = operand;
    }

    /**
     * @return where
     */
    @Override
    public @Nullable Location getLocation() {
        return location;
    }

    /**
     * @return the negated expression
     */
    public @NotNull ExpressionNode getOperand() {
        return operand;
    }
}
