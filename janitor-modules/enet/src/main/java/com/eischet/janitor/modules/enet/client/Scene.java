// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.modules.enet.client;

import org.jetbrains.annotations.NotNull;

/**
 * A scene stored on the server.
 * @param id the ID
 * @param name the name
 */
public record Scene(@NotNull String id, @NotNull String name) {

    /**
     * @return whether the server created the scene itself, e.g. to turn off all lights of a room; such names start with "~"
     */
    public boolean automatic() {
        return name.startsWith("~");
    }
}
