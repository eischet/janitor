// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.api.errors.runtime;

import com.eischet.janitor.api.JanitorScriptProcess;
import org.jetbrains.annotations.NotNull;

/** Thrown when a script nests its function calls more deeply than the Java stack allows, usually in an endless recursion. */
public class JanitorStackOverflowException extends JanitorAbortException {
    public JanitorStackOverflowException(final @NotNull JanitorScriptProcess process, final @NotNull StackOverflowError cause) {
        super(process, "too many nested calls, probably an endless recursion", JanitorStackOverflowException.class);
        initCause(cause);
    }
}
