// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.modules.enet.client;

import org.jetbrains.annotations.NotNull;
import java.util.Objects;

/**
 * A scene stored on the server.
 */
public class Scene {
    private final @NotNull String id;
    private final @NotNull String name;

    /**
     * @param id the ID
     * @param name the name
     */
    public Scene(final @NotNull String id, final @NotNull String name) {
        this.id = id;
        this.name = name;
    }

    /**
     * @return the ID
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
     * @return whether the server created the scene itself, e.g. to turn off all lights of a room; such names start with "~"
     */
    public boolean automatic() {
        return name.startsWith("~");
    }

    @Override
    public boolean equals(final Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof Scene that)) {
            return false;
        }
        return Objects.equals(id, that.id) && Objects.equals(name, that.name);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, name);
    }

    @Override
    public String toString() {
        return "Scene[id=" + id + ", name=" + name + "]";
    }
}
