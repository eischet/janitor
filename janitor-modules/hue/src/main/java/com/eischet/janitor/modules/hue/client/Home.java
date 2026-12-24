// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.modules.hue.client;

import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * Everything a bridge controls, read with a single request.
 * @param lights all lights
 * @param groups all rooms and zones
 * @param scenes all scenes
 */
public record Home(@NotNull List<Light> lights, @NotNull List<Group> groups, @NotNull List<Scene> scenes) {
}
