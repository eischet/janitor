// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.modules.hue.client;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * A scene of a room or a zone.
 * @param id the ID, which stays the same when the scene is renamed
 * @param name the name, which is often the same in several rooms
 * @param groupId the ID of its room or zone
 * @param active whether it was active when it was read
 */
public record Scene(@NotNull String id, @NotNull String name, @Nullable String groupId, boolean active) {
}
