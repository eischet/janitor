// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.api.types.builtin;

import com.eischet.janitor.api.types.JanitorObject;
import org.jetbrains.annotations.NotNull;

/** Thrown when a list, map or set would be put into itself, or when one that contains itself in a roundabout way is used. */
public class SelfReferenceException extends IllegalArgumentException {
    SelfReferenceException(final @NotNull String message) {
        super(message);
    }

    /**
     * Rejects putting a container into itself. This does not search the value: roundabout ways are found when the container is used.
     * @param container the list, map or set
     * @param value what is going to be put into it
     */
    static void reject(final @NotNull JanitorObject container, final JanitorObject value) {
        if (value == container) {
            throw new SelfReferenceException("a " + container.janitorClassName() + " cannot contain itself");
        }
    }
}
