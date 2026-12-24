// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.modules.hue.client;

/** A failed request to a Hue bridge: it cannot be reached, is not trusted, or refused the request. */
public class HueException extends RuntimeException {

    public HueException(final String message) {
        super(message);
    }

    public HueException(final String message, final Throwable cause) {
        super(message, cause);
    }
}
