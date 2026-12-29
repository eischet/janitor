// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.api.types.functions.tree;

import com.eischet.janitor.api.scopes.Location;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Access to a member, e.g. {@code item.code}, or {@code item?.code} when guarded.
 */
public non-sealed class MemberNode implements ExpressionNode {
    private final @Nullable Location location;
    private final @NotNull ExpressionNode target;
    private final @NotNull String name;
    private final boolean guarded;

    /**
     * @param location where
     * @param target the object
     * @param name the member's name
     * @param guarded true for {@code ?.}
     */
    public MemberNode(final @Nullable Location location, final @NotNull ExpressionNode target, final @NotNull String name, final boolean guarded) {
        this.location = location;
        this.target = target;
        this.name = name;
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
     * @return the member's name
     */
    public @NotNull String getName() {
        return name;
    }

    /**
     * @return true for {@code ?.}
     */
    public boolean isGuarded() {
        return guarded;
    }
}
