// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.api.types.functions.tree;

import com.eischet.janitor.api.scopes.Location;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * A call of a function by name, e.g. {@code max(a, b)}.
 */
public non-sealed class FunctionCallNode implements ExpressionNode {
    private final @Nullable Location location;
    private final @NotNull String name;
    private final @NotNull List<CallArgument> arguments;

    /**
     * @param location where
     * @param name the function's name
     * @param arguments the arguments
     */
    public FunctionCallNode(final @Nullable Location location, final @NotNull String name, final @NotNull List<CallArgument> arguments) {
        this.location = location;
        this.name = name;
        this.arguments = List.copyOf(arguments);
    }

    /**
     * @return where
     */
    @Override
    public @Nullable Location getLocation() {
        return location;
    }

    /**
     * @return the function's name
     */
    public @NotNull String getName() {
        return name;
    }

    /**
     * @return the arguments
     */
    public @NotNull List<CallArgument> getArguments() {
        return arguments;
    }
}
