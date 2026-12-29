// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.api.types.functions.tree;

import com.eischet.janitor.api.scopes.Location;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * An arithmetic operation, e.g. {@code limit + 1} or {@code today - 3d}.
 */
public non-sealed class ArithmeticNode implements ExpressionNode {
    private final @Nullable Location location;
    private final @NotNull ArithmeticOperator operator;
    private final @NotNull ExpressionNode left;
    private final @NotNull ExpressionNode right;

    /**
     * @param location where
     * @param operator the operator
     * @param left the left operand
     * @param right the right operand
     */
    public ArithmeticNode(final @Nullable Location location,
                          final @NotNull ArithmeticOperator operator,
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
    public @NotNull ArithmeticOperator getOperator() {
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
