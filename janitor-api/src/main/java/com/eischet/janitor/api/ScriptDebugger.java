// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.api;

import com.eischet.janitor.api.errors.runtime.JanitorRuntimeException;
import com.eischet.janitor.api.scopes.Location;
import com.eischet.janitor.api.scopes.Scope;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Watches script processes while they run. A host sets a debugger with {@link JanitorScriptProcess#setDebugger} in the
 * setup callback of the run method; without one, which is the default, scripts run as if there was no such thing.
 * The implementation that hosts use is {@code DebugSession}.
 */
@FunctionalInterface
public interface ScriptDebugger {

    /**
     * Called when the debugger is set on a process.
     * @param process the process, which has not started yet
     * @return receives the events of this process, always on the thread that runs the script
     */
    @NotNull Hooks attach(@NotNull JanitorScriptProcess process);

    /** Receives what happens in one process. The interpreter waits while a method runs, so a debugger pauses a script by not returning. */
    interface Hooks {

        /**
         * A statement is about to be executed.
         * @param location the location of the statement, the same object on every execution
         * @throws JanitorRuntimeException to end the script
         */
        void beforeStatement(@NotNull Location location) throws JanitorRuntimeException;

        /**
         * A statement failed. Statements around it report the same error again as it passes through them.
         * @param location the location of the statement
         * @param error    the error
         * @throws JanitorRuntimeException to end the script
         */
        void statementFailed(@NotNull Location location, @NotNull Throwable error) throws JanitorRuntimeException;

        /**
         * A function or lambda was called; its scope is the current scope of the process, still without the parameters.
         * @param name         the name of the function
         * @param location     where the function is defined
         * @param closureScope the scope in which the function was created
         * @param moduleScope  the scope of the module that the function belongs to, or null
         */
        void enterFunction(@NotNull String name, @NotNull Location location, @NotNull Scope closureScope, @Nullable Scope moduleScope);

        /** The function that was entered last ends, normally or with an error. */
        void exitFunction();
    }

}
