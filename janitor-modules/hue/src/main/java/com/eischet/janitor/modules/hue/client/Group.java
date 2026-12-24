// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.modules.hue.client;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * A room or a zone, in the state it had when it was read. A light is in one room at most, but may be in several zones.
 * @param id the ID, which stays the same when the group is renamed
 * @param name the name
 * @param zone true for a zone, false for a room
 * @param controlId the ID under which the bridge switches all lights of the group at once; null if it has no lights
 * @param on whether any of its lights is on
 * @param brightness the average brightness of its lights in percent, or null if unknown
 * @param lightIds the IDs of its lights
 */
public record Group(@NotNull String id, @NotNull String name, boolean zone, @Nullable String controlId, boolean on,
                    @Nullable Double brightness, @NotNull List<String> lightIds) {
}
