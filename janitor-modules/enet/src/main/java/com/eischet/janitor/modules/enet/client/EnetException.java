// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.modules.enet.client;

/** A failed request to an eNet server: it cannot be reached, refused the login, or answered with an error. */
public class EnetException extends RuntimeException {

    public EnetException(final String message) {
        super(message);
    }

    public EnetException(final String message, final Throwable cause) {
        super(message, cause);
    }
}
