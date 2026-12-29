// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.api.types.functions.tree;

import com.eischet.janitor.api.scopes.Location;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * A method call, e.g. {@code item.name.startsWith("A")}.
 */
public non-sealed class MethodCallNode implements ExpressionNode {
    private final @Nullable Location location;
    private final @NotNull ExpressionNode target;
    private final @NotNull String name;
    private final @NotNull List<CallArgument> arguments;
    private final boolean guarded;

    /**
     * @param location where
     * @param target the object
     * @param name the method's name
     * @param arguments the arguments
     * @param guarded true for {@code ?.}
     */
    public MethodCallNode(final @Nullable Location location,
                          final @NotNull ExpressionNode target,
                          final @NotNull String name,
                          final @NotNull List<CallArgument> arguments,
                          final boolean guarded) {
        this.location = location;
        this.target = target;
        this.name = name;
        this.arguments = List.copyOf(arguments);
        this.guarded = guarded;
    }

    /**
     * @return where
     */
    @Override
    public @Nullable Location getLocation() {
        return location;
    }

    /**
     * @return the object
     */
    public @NotNull ExpressionNode getTarget() {
        return target;
    }

    /**
     * @return the method's name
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

    /**
     * @return true for {@code ?.}
     */
    public boolean isGuarded() {
        return guarded;
    }
}
