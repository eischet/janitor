// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.runtime;


import com.eischet.janitor.api.JanitorRuntime;
import com.eischet.janitor.api.JanitorScriptProcess;
import com.eischet.janitor.api.types.JanitorCleanupRequired;
import com.eischet.janitor.api.types.functions.JCallArgs;
import com.eischet.janitor.api.errors.runtime.*;
import com.eischet.janitor.api.metadata.MetaDataKey;
import com.eischet.janitor.api.metadata.MetaDataMap;
import com.eischet.janitor.api.scopes.Location;
import com.eischet.janitor.api.scopes.Scope;
import com.eischet.janitor.api.scopes.ScopedVariable;
import com.eischet.janitor.api.scopes.VariableScope;
import com.eischet.janitor.api.types.builtin.JNull;
import com.eischet.janitor.api.types.builtin.JString;
import com.eischet.janitor.api.types.builtin.Traversal;
import com.eischet.janitor.api.types.JanitorObject;
import com.eischet.janitor.logging.JanitorLogger;
import com.eischet.janitor.template.TemplateParser;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import com.eischet.janitor.api.ScriptDebugger;
import com.eischet.janitor.api.ValueGuard;
import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;

/** Base class for script processes: it manages the scopes, the closure scopes and the cleanup of resources while a script runs. */
public abstract class AbstractScriptProcess implements JanitorScriptProcess {

    private static final JanitorLogger log = JanitorLogger.getLogger(AbstractScriptProcess.class);

    static {
        // Java never tries again to initialize a class after this has failed. If the first script error of all came from a stack
        // overflow, that would happen to the errors, and no script could report an error anymore until the JVM is restarted.
        for (final Class<?> error : List.of(JanitorRuntimeException.class, JanitorStackOverflowException.class, JanitorNativeException.class,
            JanitorArgumentException.class, JanitorNameException.class, JanitorTypeException.class, JanitorNotImplementedException.class,
            JanitorInternalException.class, JanitorScriptThrownException.class, JanitorCancelledException.class,
            JanitorTimeLimitExceededException.class, JanitorInstructionLimitExceededException.class)) {
            try {
                Class.forName(error.getName(), true, error.getClassLoader());
            } catch (ClassNotFoundException e) {
                throw new IllegalStateException(e);
            }
        }
    }

    private final JanitorRuntime runtime;
    private final VariableScope mainScope;
    private final @NotNull String processName;
    private final MetaDataMap metaData = new MetaDataMap();
    private VariableScope currentScope;
    private final LinkedList<JanitorCleanupRequired> cleanupList = new LinkedList<>();

    private JanitorObject scriptResult = JNull.NULL;
    private @Nullable ValueGuard valueGuard;
    private @Nullable ScriptDebugger debugger;
    private @Nullable ScriptDebugger.Hooks debugHooks;

    /**
     * Constructor.
     * @param runtime the runtime to work with
     * @param mainScope the script scope to start with
     */
    public AbstractScriptProcess(final JanitorRuntime runtime, final VariableScope mainScope, final @NotNull String processName) {
        this.runtime = runtime;
        this.mainScope = mainScope;
        this.currentScope = mainScope;
        this.processName = processName;
    }

    @Override
    public void setValueGuard(final @Nullable ValueGuard guard) {
        this.valueGuard = guard;
    }

    @Override
    public @Nullable ValueGuard getValueGuard() {
        return valueGuard;
    }

    @Override
    public @NotNull JanitorObject guard(final @NotNull JanitorObject value) throws JanitorRuntimeException {
        final ValueGuard guard = valueGuard;
        return guard == null ? value : guard.guard(this, value);
    }

    @Override
    public void setDebugger(final @Nullable ScriptDebugger debugger) {
        this.debugHooks = debugger == null ? null : debugger.attach(this);
        this.debugger = debugger;
    }

    @Override
    public @Nullable ScriptDebugger getDebugger() {
        return debugger;
    }

    @Override
    public @Nullable ScriptDebugger.Hooks getDebugHooks() {
        return debugHooks;
    }

    // lets the debugger run code of its own in this process, which is not watched itself
    void restoreDebugger(final @Nullable ScriptDebugger debugger, final @Nullable ScriptDebugger.Hooks hooks) {
        this.debugger = debugger;
        this.debugHooks = hooks;
    }

    @Override
    public @NotNull String getProcessName() {
        return processName;
    }

    @Override
    public <K> @Nullable K getMetaData(final @NotNull MetaDataKey<K> key) {
        final K value = metaData.get(key);
        return value != null ? value : getEnvironment().getMetaData(key);
    }

    @Override
    public <K> void setMetaData(final @NotNull MetaDataKey<K> key, final @Nullable K value) {
        metaData.put(key, value);
    }

    @Override
    public @NotNull MetaDataMap copyMetaData() {
        final MetaDataMap copy = new MetaDataMap();
        copy.putAll(metaData);
        return copy;
    }

    @Override
    public void inheritMetaData(final @NotNull JanitorScriptProcess parent) {
        metaData.putAll(parent.copyMetaData());
        final ValueGuard parentGuard = parent.getValueGuard();
        if (parentGuard != null) {
            valueGuard = parentGuard;
        }
        if (parent.getDebugger() != null) {
            setDebugger(parent.getDebugger());
        }
    }

    @Override
    public JString expandTemplate(final JString template, final JCallArgs arguments) throws JanitorRuntimeException {
        return TemplateParser.expand(getRuntime(), this, template, arguments);
        // return runningScript.getRuntime().expand(runningScript, self, arguments);
        // return CSString.of(self.getHostValue().formatted(arguments.getList().stream().map(CSObj::getHostValue).toArray()));

    }

    @Override
    public void pushModuleScope(final Scope moduleScope) {
        log.debug("pushing module scope: {} on top of current scope {}", moduleScope, currentScope);
        currentScope = VariableScope.createFreshModuleScope(moduleScope, currentScope);
    }

    @Override
    public void popModuleScope(final Scope moduleScope) {
        log.debug("popping module scope: {}", moduleScope);
        if (currentScope.getModuleScope() != moduleScope) {
            log.warn("popModuleScope: currentScope.moduleScope = {}, but expected {}", currentScope.getModuleScope(), moduleScope);
        }
        currentScope = parentFrame(currentScope);
        log.debug("  current scope is now: {}", currentScope);
    }

    @Override
    public void pushClosureScope(final Scope closureScope) {
        currentScope.setClosureScope(closureScope);
    }

    @Override
    public void popClosureScope(final Scope closureScope) {
        // the scope of the call keeps it, because closures created in the function still need it after the call
        if (currentScope.getEnclosingScope() != closureScope) {
            trace(() -> String.format("popClosureScope: scope = %s, but expected %s", currentScope.getEnclosingScope(), closureScope));
        }
    }

    /**
     * Looks up a name for reading: first in the scopes around the running code, from the innermost block outwards. The
     * variables of whoever called the running function are never found, nor are those of a script that uses a module by the
     * functions of that module.
     */
    @Override
    public JanitorObject lookup(final String text) {
        for (Scope at = currentScope; at != null; at = enclosing(at)) {
            final JanitorObject value = at.get(this, text);
            if (value != null) {
                return value;
            }
        }
        return null;
    }

    private static @Nullable Scope enclosing(final Scope scope) {
        return scope instanceof VariableScope variables ? variables.getEnclosingScope() : scope.getParent();
    }

    private boolean isPlainScope(final @Nullable Scope scope) {
        return scope instanceof VariableScope && scope != getEnvironment().getBuiltinScope();
    }

    // a block or module scope ends where it was entered, so its parent is the frame below it
    private static VariableScope parentFrame(final VariableScope scope) {
        return (VariableScope) scope.getParent();
    }

    @Override
    public Location getCurrentLocation() {
        return currentScope.getIp();
    }

    @Override
    public void setCurrentLocation(final Location ip) {
        currentScope.setIp(ip);
    }

    @Override
    public JanitorObject getScriptResult() {
        return scriptResult;
    }

    @Override
    public void setScriptResult(final JanitorObject scriptResult) {
        this.scriptResult = scriptResult;
    }

    @Override
    public VariableScope getMainScope() {
        return mainScope;
    }

    @Override
    @NotNull
    public VariableScope getCurrentScope() {
        return currentScope;
    }

    @Override
    public JanitorRuntime getRuntime() {
        return runtime;
    }

    @Override
    public void enterBlock(final Location location) {
        this.currentScope = VariableScope.createFreshBlockScope(location, currentScope);
    }

    @Override
    public void exitBlock() {
        currentScope.janitorLeaveScope();
        this.currentScope = parentFrame(currentScope);
    }

    /**
     * Looks up a name for an assignment: only in the scopes around the running code, from the innermost block outwards, so that a
     * function cannot change variables of whoever called it by accident.
     */
    /**
     * Turns a Java stack overflow into an error that ends the script. The overflow can hit the interpreter anywhere, also while it enters
     * or leaves a block, so the scopes are reset to what they were at the place that catches it.
     * @param process the running script
     * @param scope the scope at the place that catches the overflow
     * @param cause the overflow
     * @return the error to throw
     */
    public static @NotNull JanitorStackOverflowException stackOverflow(final @NotNull JanitorScriptProcess process, final @NotNull Scope scope, final @NotNull StackOverflowError cause) {
        requireStack();
        Traversal.reset();
        if (process instanceof AbstractScriptProcess running && scope instanceof VariableScope variables) {
            running.currentScope = variables;
        }
        return new JanitorStackOverflowException(process, cause);
    }

    static void requireStack() {
        requireStack(500, 0, 0, 0, 0);
    }

    // Overflows again if there is little room left. Creating the error in too little room is not safe: java.util.regex, for example,
    // turns an overflow into an exception that looks like an invalid pattern.
    private static long requireStack(final int calls, final long a, final long b, final long c, final long d) {
        return calls == 0 ? a + b + c + d : requireStack(calls - 1, b + 1, c + 1, d + 1, a + 1) + calls;
    }

    @Override
    public @Nullable ScopedVariable lookupScopedVar(final String id) {
        Scope outermost = null;
        for (Scope at = currentScope; at != null; at = enclosing(at)) {
            final JanitorObject variable = at.get(this, id);
            if (variable != null) {
                // the function of a module shadows a built-in name in its module, not in the script that calls it
                final boolean inModule = at == getEnvironment().getBuiltinScope() && outermost != null && outermost != mainScope;
                return new ScopedVariable(inModule ? outermost : at, variable);
            }
            if (isPlainScope(at)) {
                outermost = at;
            }
        }
        return null;
    }

    @Override
    public List<Location> getStackTrace() {
        final List<Location> stack = new ArrayList<>();
        Scope scope = getCurrentScope();
        while (scope != null) {
            if (scope instanceof VariableScope variables) {
                if (variables.getIp() != null) {
                    stack.add(variables.getIp());
                } else if (variables.getLocation() != null) {
                    stack.add(variables.getLocation());
                }
            }
            scope = scope.getParent();
        }
        return stack;
    }


    @Override
    public void registerCleanable(final JanitorCleanupRequired cleanable) {
        if (!cleanupList.contains(cleanable)) {
            cleanupList.add(cleanable);
        } else {
            trace(() -> "cleanable already registered: " + cleanable);
        }
    }

    /** Calls the cleanup method of all objects that require cleanup, e.g. to close files that a script left open. */
    protected void processCleanups() {
        for (final JanitorCleanupRequired janitorCleanupRequired : cleanupList) {
            janitorCleanupRequired.janitorCleanup();
        }
    }

}
