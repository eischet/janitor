// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.modules.hue.client;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Objects;

/**
 * A room or a zone, in the state it had when it was read. A light is in one room at most, but may be in several zones.
 */
public class Group {
    private final @NotNull String id;
    private final @NotNull String name;
    private final boolean zone;
    private final @Nullable String controlId;
    private final boolean on;
    private final @Nullable Double brightness;
    private final @NotNull List<String> lightIds;

    /**
     * @param id the ID, which stays the same when the group is renamed
     * @param name the name
     * @param zone true for a zone, false for a room
     * @param controlId the ID under which the bridge switches all lights of the group at once; null if it has no lights
     * @param on whether any of its lights is on
     * @param brightness the average brightness of its lights in percent, or null if unknown
     * @param lightIds the IDs of its lights
     */
    public Group(final @NotNull String id,
                 final @NotNull String name,
                 final boolean zone,
                 final @Nullable String controlId,
                 final boolean on,
                 final @Nullable Double brightness,
                 final @NotNull List<String> lightIds) {
        this.id = id;
        this.name = name;
        this.zone = zone;
        this.controlId = controlId;
        this.on = on;
        this.brightness = brightness;
        this.lightIds = lightIds;
    }

    /**
     * @return the ID, which stays the same when the group is renamed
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
     * @return true for a zone, false for a room
     */
    public boolean isZone() {
        return zone;
    }

    /**
     * @return the ID under which the bridge switches all lights of the group at once; null if it has no lights
     */
    public @Nullable String getControlId() {
        return controlId;
    }

    /**
     * @return whether any of its lights is on
     */
    public boolean isOn() {
        return on;
    }

    /**
     * @return the average brightness of its lights in percent, or null if unknown
     */
    public @Nullable Double getBrightness() {
        return brightness;
    }

    /**
     * @return the IDs of its lights
     */
    public @NotNull List<String> getLightIds() {
        return lightIds;
    }

    @Override
    public boolean equals(final Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof Group that)) {
            return false;
        }
        return Objects.equals(id, that.id)
                && Objects.equals(name, that.name)
                && zone == that.zone
                && Objects.equals(controlId, that.controlId)
                && on == that.on
                && Objects.equals(brightness, that.brightness)
                && Objects.equals(lightIds, that.lightIds);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, name, zone, controlId, on, brightness, lightIds);
    }

    @Override
    public String toString() {
        return "Group[id=" + id + ", name=" + name + ", zone=" + zone + ", controlId=" + controlId + ", on=" + on + ", brightness=" + brightness + ", lightIds=" + lightIds + "]";
    }
}
