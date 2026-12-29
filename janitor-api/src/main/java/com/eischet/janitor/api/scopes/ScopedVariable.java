// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.api.scopes;

import com.eischet.janitor.api.types.JanitorObject;
import org.jetbrains.annotations.NotNull;
import java.util.Objects;

/**
 * A variable that a lookup found, with the scope that defines it, e.g. to assign to it there.
 */
public class ScopedVariable {
    private final @NotNull Scope scope;
    private final @NotNull JanitorObject variable;

    /**
     * @param scope the scope that defines the variable
     * @param variable its value
     */
    public ScopedVariable(final @NotNull Scope scope, final @NotNull JanitorObject variable) {
        this.scope = scope;
        this.variable = variable;
    }

    /**
     * @return the scope that defines the variable
     */
    public @NotNull Scope getScope() {
        return scope;
    }

    /**
     * @return its value
     */
    public @NotNull JanitorObject getVariable() {
        return variable;
    }

    @Override
    public boolean equals(final Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof ScopedVariable that)) {
            return false;
        }
        return Objects.equals(scope, that.scope) && Objects.equals(variable, that.variable);
    }

    @Override
    public int hashCode() {
        return Objects.hash(scope, variable);
    }

    @Override
    public String toString() {
        return "ScopedVariable[scope=" + scope + ", variable=" + variable + "]";
    }
}
