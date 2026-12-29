// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.modules.hue.client;

import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Objects;

/**
 * Everything a bridge controls, read with a single request.
 */
public class Home {
    private final @NotNull List<Light> lights;
    private final @NotNull List<Group> groups;
    private final @NotNull List<Scene> scenes;

    /**
     * @param lights all lights
     * @param groups all rooms and zones
     * @param scenes all scenes
     */
    public Home(final @NotNull List<Light> lights, final @NotNull List<Group> groups, final @NotNull List<Scene> scenes) {
        this.lights = lights;
        this.groups = groups;
        this.scenes = scenes;
    }

    /**
     * @return all lights
     */
    public @NotNull List<Light> getLights() {
        return lights;
    }

    /**
     * @return all rooms and zones
     */
    public @NotNull List<Group> getGroups() {
        return groups;
    }

    /**
     * @return all scenes
     */
    public @NotNull List<Scene> getScenes() {
        return scenes;
    }

    @Override
    public boolean equals(final Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof Home that)) {
            return false;
        }
        return Objects.equals(lights, that.lights) && Objects.equals(groups, that.groups) && Objects.equals(scenes, that.scenes);
    }

    @Override
    public int hashCode() {
        return Objects.hash(lights, groups, scenes);
    }

    @Override
    public String toString() {
        return "Home[lights=" + lights + ", groups=" + groups + ", scenes=" + scenes + "]";
    }
}
