// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.modules.hue.client;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import java.util.Objects;

/**
 * A scene of a room or a zone.
 */
public class Scene {
    private final @NotNull String id;
    private final @NotNull String name;
    private final @Nullable String groupId;
    private final boolean active;

    /**
     * @param id the ID, which stays the same when the scene is renamed
     * @param name the name, which is often the same in several rooms
     * @param groupId the ID of its room or zone
     * @param active whether it was active when it was read
     */
    public Scene(final @NotNull String id, final @NotNull String name, final @Nullable String groupId, final boolean active) {
        this.id = id;
        this.name = name;
        this.groupId = groupId;
        this.active = active;
    }

    /**
     * @return the ID, which stays the same when the scene is renamed
     */
    public @NotNull String getId() {
        return id;
    }

    /**
     * @return the name, which is often the same in several rooms
     */
    public @NotNull String getName() {
        return name;
    }

    /**
     * @return the ID of its room or zone
     */
    public @Nullable String getGroupId() {
        return groupId;
    }

    /**
     * @return whether it was active when it was read
     */
    public boolean isActive() {
        return active;
    }

    @Override
    public boolean equals(final Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof Scene that)) {
            return false;
        }
        return Objects.equals(id, that.id) && Objects.equals(name, that.name) && Objects.equals(groupId, that.groupId) && active == that.active;
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, name, groupId, active);
    }

    @Override
    public String toString() {
        return "Scene[id=" + id + ", name=" + name + ", groupId=" + groupId + ", active=" + active + "]";
    }
}
