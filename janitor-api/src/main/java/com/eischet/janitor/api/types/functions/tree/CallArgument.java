// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.api.types.functions.tree;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * An argument of a call.
 */
public class CallArgument {
    private final @Nullable String name;
    private final @NotNull ExpressionNode value;

    /**
     * @param name the name of a named argument, or null for a positional one
     * @param value the value
     */
    public CallArgument(final @Nullable String name, final @NotNull ExpressionNode value) {
        this.name = name;
        this.value = value;
    }

    /**
     * @return the name of a named argument, or null for a positional one
     */
    public @Nullable String getName() {
        return name;
    }

    /**
     * @return the value
     */
    public @NotNull ExpressionNode getValue() {
        return value;
    }
}
