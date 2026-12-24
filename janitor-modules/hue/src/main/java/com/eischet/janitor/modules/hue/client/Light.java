// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.modules.hue.client;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * A light, in the state it had when it was read.
 * @param id the ID, which stays the same when the light is renamed
 * @param name the name
 * @param on whether it is on
 * @param brightness the brightness in percent, which a light also has while it is off; null if it cannot be dimmed
 * @param reachable whether the bridge can reach it; false e.g. if a wall switch cut its power
 */
public record Light(@NotNull String id, @NotNull String name, boolean on, @Nullable Double brightness, boolean reachable) {
}
