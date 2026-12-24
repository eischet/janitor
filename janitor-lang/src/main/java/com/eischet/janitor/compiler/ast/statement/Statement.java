// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.compiler.ast.statement;

import com.eischet.janitor.api.JanitorScriptProcess;
import com.eischet.janitor.api.ScriptDebugger;
import com.eischet.janitor.api.errors.glue.JanitorControlFlowException;
import com.eischet.janitor.api.errors.runtime.JanitorError;
import com.eischet.janitor.api.errors.runtime.JanitorRuntimeException;
import com.eischet.janitor.api.scopes.Location;
import com.eischet.janitor.compiler.ast.AstNode;
import com.eischet.janitor.toolbox.json.api.JsonExportable;

/**
 * Base class for all kinds of statements.
 */
public abstract class Statement extends AstNode implements JsonExportable {
    /**
     * Constructor.
     * @param location where
     */
    public Statement(final Location location) {
        super(location);
    }

    /**
     * Execute this statement as a step of the script, which a debugger gets to see. Everything that executes a list of
     * statements calls this instead of {@link #execute}.
     * @param process the script process
     * @throws JanitorRuntimeException if something goes wrong
     * @throws JanitorControlFlowException on control flow events
     */
    public final void executeStep(final JanitorScriptProcess process) throws JanitorRuntimeException, JanitorControlFlowException {
        final ScriptDebugger.Hooks hooks = process.getDebugHooks();
        if (hooks == null || !isStep()) {
            execute(process);
        } else {
            hooks.beforeStatement(getLocation());
            try {
                execute(process);
            } catch (JanitorRuntimeException | RuntimeException e) {
                hooks.statementFailed(getLocation(), e);
                throw e;
            }
        }
    }

    /**
     * @return true if a debugger can stop at this statement; false for statements that only group others or do nothing
     */
    public boolean isStep() {
        return true;
    }

    /**
     * Execute this statement.
     * @param process the script process
     * @throws JanitorRuntimeException if something goes wrong
     * @throws JanitorControlFlowException on control flow events, which are currently implemented as exceptions
     */
    public abstract void execute(final JanitorScriptProcess process) throws JanitorRuntimeException, JanitorControlFlowException, JanitorError;

}
