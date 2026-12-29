// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.modules.hue.client;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import java.util.Objects;

/**
 * A light, in the state it had when it was read.
 */
public class Light {
    private final @NotNull String id;
    private final @NotNull String name;
    private final boolean on;
    private final @Nullable Double brightness;
    private final boolean reachable;

    /**
     * @param id the ID, which stays the same when the light is renamed
     * @param name the name
     * @param on whether it is on
     * @param brightness the brightness in percent, which a light also has while it is off; null if it cannot be dimmed
     * @param reachable whether the bridge can reach it; false e.g. if a wall switch cut its power
     */
    public Light(final @NotNull String id, final @NotNull String name, final boolean on, final @Nullable Double brightness, final boolean reachable) {
        this.id = id;
        this.name = name;
        this.on = on;
        this.brightness = brightness;
        this.reachable = reachable;
    }

    /**
     * @return the ID, which stays the same when the light is renamed
     */
    public @NotNull String getId() {
        return id;
    }

    /**
     * @return the name
     */
    public @NotNull String getName() {
        return name;
    }

    /**
     * @return whether it is on
     */
    public boolean isOn() {
        return on;
    }

    /**
     * @return the brightness in percent, which a light also has while it is off; null if it cannot be dimmed
     */
    public @Nullable Double getBrightness() {
        return brightness;
    }

    /**
     * @return whether the bridge can reach it; false e.g. if a wall switch cut its power
     */
    public boolean isReachable() {
        return reachable;
    }

    @Override
    public boolean equals(final Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof Light that)) {
            return false;
        }
        return Objects.equals(id, that.id)
                && Objects.equals(name, that.name)
                && on == that.on
                && Objects.equals(brightness, that.brightness)
                && reachable == that.reachable;
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, name, on, brightness, reachable);
    }

    @Override
    public String toString() {
        return "Light[id=" + id + ", name=" + name + ", on=" + on + ", brightness=" + brightness + ", reachable=" + reachable + "]";
    }
}
