// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.api.types.functions.tree;

import com.eischet.janitor.api.scopes.Location;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * A list literal, e.g. {@code ["A", "B"]}.
 */
public non-sealed class ListNode implements ExpressionNode {
    private final @Nullable Location location;
    private final @NotNull List<ExpressionNode> elements;

    /**
     * @param location where
     * @param elements the elements
     */
    public ListNode(final @Nullable Location location, final @NotNull List<ExpressionNode> elements) {
        this.location = location;
        this.elements = List.copyOf(elements);
    }

    /**
     * @return where
     */
    @Override
    public @Nullable Location getLocation() {
        return location;
    }

    /**
     * @return the elements
     */
    public @NotNull List<ExpressionNode> getElements() {
        return elements;
    }
}
