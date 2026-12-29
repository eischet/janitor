// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.api.types.functions.tree;

import com.eischet.janitor.api.scopes.Location;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * A logical combination, e.g. {@code a and b} or {@code a || b}.
 */
public non-sealed class LogicNode implements ExpressionNode {
    private final @Nullable Location location;
    private final @NotNull LogicOperator operator;
    private final @NotNull ExpressionNode left;
    private final @NotNull ExpressionNode right;

    /**
     * @param location where
     * @param operator the operator
     * @param left the left operand
     * @param right the right operand
     */
    public LogicNode(final @Nullable Location location,
                     final @NotNull LogicOperator operator,
                     final @NotNull ExpressionNode left,
                     final @NotNull ExpressionNode right) {
        this.location = location;
        this.operator = operator;
        this.left = left;
        this.right = right;
    }

    /**
     * @return where
     */
    @Override
    public @Nullable Location getLocation() {
        return location;
    }

    /**
     * @return the operator
     */
    public @NotNull LogicOperator getOperator() {
        return operator;
    }

    /**
     * @return the left operand
     */
    public @NotNull ExpressionNode getLeft() {
        return left;
    }

    /**
     * @return the right operand
     */
    public @NotNull ExpressionNode getRight() {
        return right;
    }
}
