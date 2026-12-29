// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.runtime;

import com.eischet.janitor.api.JanitorScriptProcess;
import com.eischet.janitor.api.ScriptDebugger;
import com.eischet.janitor.api.errors.compiler.JanitorCompilerException;
import com.eischet.janitor.api.errors.runtime.JanitorAbortException;
import com.eischet.janitor.api.errors.runtime.JanitorCancelledException;
import com.eischet.janitor.api.errors.runtime.JanitorRuntimeException;
import com.eischet.janitor.api.scopes.Location;
import com.eischet.janitor.api.scopes.Scope;
import com.eischet.janitor.api.scopes.ScriptSource;
import com.eischet.janitor.compiler.ast.expression.Expression;
import com.eischet.janitor.logging.JanitorLogger;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.Unmodifiable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.Objects;

/**
 * Debugs scripts: pauses them at breakpoints, after single steps and at errors, and lets the host look into them.
 * <p>
 * The host sets the session on every run it wants to debug, {@code script.run(runtime, p -> p.setDebugger(session))}, and
 * learns from the {@link Listener} when a script pauses. The thread of the script then waits until the host continues it
 * through the {@link PausedScript}, or closes the session. One session can watch several scripts, which pause and
 * continue independently. All methods can be called from any thread.
 * </p>
 * <p>
 * Whoever uses a session sees the variables of the script and can run code with the script's rights.
 * </p>
 */
public class DebugSession implements ScriptDebugger, AutoCloseable {

    private static final JanitorLogger log = JanitorLogger.getLogger(DebugSession.class);

    /** Learns that a script paused. */
    @FunctionalInterface
    public interface Listener {
        /**
         * Called on the thread of the script, which starts to wait when this method returns. It should therefore only pass
         * the script on, e.g. to a user interface; it can also continue the script right away.
         * @param script the paused script
         */
        void paused(@NotNull PausedScript script);
    }

    /**
     * A line at which scripts pause. If no statement starts on the line, the next statement below it is used; if several
     * start there, the first one.
     */
    public static class Breakpoint {
        private final int line;
        private final @Nullable String condition;

        /**
         * @param line the line, starting at 1
         * @param condition an expression, or null; the script only pauses if it is true, or if it cannot be evaluated
         */
        public Breakpoint(final int line, final @Nullable String condition) {
            this.line = line;
            this.condition = condition;
        }

        /**
         * @return the line, starting at 1
         */
        public int getLine() {
            return line;
        }

        /**
         * @return an expression, or null; the script only pauses if it is true, or if it cannot be evaluated
         */
        public @Nullable String getCondition() {
            return condition;
        }

        /**
         * @param line the line, starting at 1
         */
        public Breakpoint(final int line) {
            this(line, null);
        }

        @Override
        public boolean equals(final Object other) {
            if (this == other) {
                return true;
            }
            if (!(other instanceof Breakpoint that)) {
                return false;
            }
            return line == that.line && Objects.equals(condition, that.condition);
        }

        @Override
        public int hashCode() {
            return Objects.hash(line, condition);
        }

        @Override
        public String toString() {
            return "Breakpoint[line=" + line + ", condition=" + condition + "]";
        }
    }

    enum Mode {RUN, INTO, OVER, OUT}

    // the breakpoints of one module; it is replaced as a whole, so that scripts can use it without a lock
    private static class ModuleBreakpoints {
        private final @Unmodifiable List<Breakpoint> breakpoints;
        private final Map<ScriptSource, Map<Location, List<Breakpoint>>> resolved;

        ModuleBreakpoints(final @Unmodifiable List<Breakpoint> breakpoints, final Map<ScriptSource, Map<Location, List<Breakpoint>>> resolved) {
            this.breakpoints = breakpoints;
            this.resolved = resolved;
        }

        public @Unmodifiable List<Breakpoint> getBreakpoints() {
            return breakpoints;
        }

        public Map<ScriptSource, Map<Location, List<Breakpoint>>> getResolved() {
            return resolved;
        }

        @NotNull List<Breakpoint> at(final @NotNull Location location) {
            return resolved.computeIfAbsent(location.getModule(), this::resolve).getOrDefault(location, List.of());
        }

        private Map<Location, List<Breakpoint>> resolve(final ScriptSource source) {
            final Map<Location, List<Breakpoint>> result = new IdentityHashMap<>();
            for (final Breakpoint breakpoint : breakpoints) {
                for (final Location location : source.getStatementLocations()) {
                    if (location.getLine() >= breakpoint.getLine()) {
                        result.computeIfAbsent(location, ignored -> new ArrayList<>()).add(breakpoint);
                        break;
                    }
                }
            }
            return result;
        }

        @Override
        public boolean equals(final Object other) {
            if (this == other) {
                return true;
            }
            if (!(other instanceof ModuleBreakpoints that)) {
                return false;
            }
            return Objects.equals(breakpoints, that.breakpoints) && Objects.equals(resolved, that.resolved);
        }

        @Override
        public int hashCode() {
            return Objects.hash(breakpoints, resolved);
        }

        @Override
        public String toString() {
            return "ModuleBreakpoints[breakpoints=" + breakpoints + ", resolved=" + resolved + "]";
        }
    }

    private final @NotNull Listener listener;
    private final Map<String, ModuleBreakpoints> breakpoints = new ConcurrentHashMap<>();
    private final Map<String, ModuleBreakpoints> breakpointsByOrigin = new ConcurrentHashMap<>();
    private final Set<PausedScript> pausedScripts = ConcurrentHashMap.newKeySet();
    private volatile boolean pauseOnErrors = false;
    private final AtomicInteger pauseRequests = new AtomicInteger();
    private final AtomicBoolean closed = new AtomicBoolean();

    /**
     * @param listener learns when a script pauses
     */
    public DebugSession(final @NotNull Listener listener) {
        this.listener = listener;
    }

    /**
     * Replaces the breakpoints of a script or module; this also works while scripts are running.
     * @param moduleName  the name under which the script was compiled
     * @param breakpoints all its breakpoints, empty to remove them
     */
    public void setBreakpoints(final @NotNull String moduleName, final @NotNull Collection<Breakpoint> breakpoints) {
        replace(this.breakpoints, moduleName, breakpoints);
    }

    /**
     * Replaces the breakpoints of the script or module with this origin, e.g. of a file; unlike the name, it tells files of the
     * same name in different directories apart. A module pauses at the breakpoints of its name and at those of its origin.
     * @param origin      where the source came from, exactly as the script was compiled with it, see {@link ScriptSource#getOrigin()}
     * @param breakpoints all its breakpoints, empty to remove them
     */
    public void setBreakpointsByOrigin(final @NotNull String origin, final @NotNull Collection<Breakpoint> breakpoints) {
        replace(breakpointsByOrigin, origin, breakpoints);
    }

    private static void replace(final Map<String, ModuleBreakpoints> target, final String key, final Collection<Breakpoint> breakpoints) {
        if (breakpoints.isEmpty()) {
            target.remove(key);
        } else {
            target.put(key, new ModuleBreakpoints(List.copyOf(breakpoints), new ConcurrentHashMap<>()));
        }
    }

    private List<Breakpoint> breakpointsAt(final Location location) {
        final ModuleBreakpoints ofName = breakpoints.get(location.getModule().getName());
        final List<Breakpoint> byName = ofName == null ? List.of() : ofName.at(location);
        final String origin = location.getModule().getOrigin();
        final ModuleBreakpoints ofOrigin = origin == null ? null : breakpointsByOrigin.get(origin);
        final List<Breakpoint> byOrigin = ofOrigin == null ? List.of() : ofOrigin.at(location);
        if (byName.isEmpty() || byOrigin.isEmpty()) {
            return byName.isEmpty() ? byOrigin : byName;
        }
        final List<Breakpoint> both = new ArrayList<>(byName);
        both.addAll(byOrigin);
        return both;
    }

    /**
     * Pauses scripts where an error occurs, even if the script catches it. Off by default.
     * @param pauseOnErrors true to pause
     */
    public void setPauseOnErrors(final boolean pauseOnErrors) {
        this.pauseOnErrors = pauseOnErrors;
    }

    /**
     * Pauses all scripts of this session that are running right now, each before its next statement, e.g. to see what a script
     * is doing that does not end. A script that waits for native code pauses when that returns; a loop with an empty body
     * has no statement to pause at. Scripts that are already paused are not affected.
     */
    public void pause() {
        pauseRequests.incrementAndGet();
    }

    /**
     * @return the scripts that are paused right now
     */
    public @NotNull @Unmodifiable List<PausedScript> getPausedScripts() {
        return List.copyOf(pausedScripts);
    }

    /** Ends the session: all paused scripts continue, and none pauses again. */
    @Override
    public void close() {
        closed.set(true); // this also cancels conditions that are being evaluated
        pausedScripts.forEach(PausedScript::resume);
    }

    @Override
    public @NotNull Hooks attach(final @NotNull JanitorScriptProcess process) {
        if (process instanceof RunningScriptProcess running) {
            return new Watcher(running);
        }
        throw new IllegalArgumentException("cannot debug " + process.getClass().getName());
    }

    /** A function call in progress; the first one is the script itself. Only used on the thread of the script. */
    static class Call {
        final @NotNull String name;
        final @NotNull Scope scope;
        final @Nullable Scope closureScope;
        final @Nullable Scope moduleScope;
        @Nullable Location location;

        Call(final @NotNull String name, final @NotNull Scope scope, final @Nullable Scope closureScope, final @Nullable Scope moduleScope, final @Nullable Location location) {
            this.name = name;
            this.scope = scope;
            this.closureScope = closureScope;
            this.moduleScope = moduleScope;
            this.location = location;
        }
    }

    /** Follows one process and decides where it pauses. Only used on the thread of the script. */
    private class Watcher implements Hooks {

        private final RunningScriptProcess process;
        private final ArrayList<Call> calls = new ArrayList<>();
        private final Map<Breakpoint, Expression> conditions = new IdentityHashMap<>();
        private Mode mode = Mode.RUN;
        private int stepDepth = 0;
        private @Nullable Throwable reportedError;
        private int seenPauseRequests;

        Watcher(final RunningScriptProcess process) {
            this.process = process;
            this.seenPauseRequests = pauseRequests.get();
            // a step into a module, template or callback, and a request to pause, go on in the process that was started
            final List<Watcher> waiting = waitingWatchers();
            if (!waiting.isEmpty()) {
                final Watcher parent = waiting.getFirst();
                this.mode = parent.mode == Mode.INTO ? Mode.INTO : Mode.RUN;
                this.seenPauseRequests = parent.seenPauseRequests;
            }
            calls.add(new Call(process.getProcessName(), process.getMainScope(), null, null, null));
        }

        // those of the processes that wait for this one on the same thread, beginning with the one that started it
        private List<Watcher> waitingWatchers() {
            final List<Watcher> result = new ArrayList<>();
            for (final RunningScriptProcess waiting : process.waitingChain()) {
                if (waiting != process && waiting.getDebugHooks() instanceof Watcher watcher && watcher.session() == session()) {
                    result.add(watcher);
                }
            }
            return result;
        }

        private DebugSession session() {
            return DebugSession.this;
        }

        @Override
        public void enterFunction(final @NotNull String name, final @NotNull Location location, final @NotNull Scope closureScope, final @Nullable Scope moduleScope) {
            calls.add(new Call(name, process.getCurrentScope(), closureScope, moduleScope, location));
        }

        @Override
        public void exitFunction() {
            calls.removeLast();
            // back in the caller, "over" is about the caller: other functions that the same statement calls are not entered
            if (mode == Mode.OVER) {
                stepDepth = Math.min(stepDepth, calls.size());
            }
        }

        @Override
        public void beforeStatement(final @NotNull Location location) throws JanitorRuntimeException {
            calls.getLast().location = location;
            if (closed.get() || process.isTerminated()) {
                return;
            }
            final List<Breakpoint> here = breakpointsAt(location);
            final boolean stepped = switch (mode) {
                case RUN -> false;
                case INTO -> true;
                case OVER -> calls.size() <= stepDepth;
                case OUT -> calls.size() < stepDepth;
            };
            final boolean requested = seenPauseRequests != pauseRequests.get();
            if (here.isEmpty() && !stepped && !requested) {
                return;
            }
            final long start = System.nanoTime();
            try {
                process.setCurrentLocation(location);
                Throwable conditionError = null;
                boolean hit = false;
                for (final Breakpoint breakpoint : here) {
                    try {
                        hit = breakpoint.getCondition() == null || isTrue(breakpoint);
                    } catch (JanitorCompilerException | JanitorRuntimeException | RuntimeException | StackOverflowError e) {
                        hit = true;
                        conditionError = e;
                    }
                    if (hit) {
                        break;
                    }
                }
                if (hit) {
                    pause(PausedScript.Reason.BREAKPOINT, conditionError);
                } else if (requested) {
                    pause(PausedScript.Reason.REQUEST, null);
                } else if (stepped) {
                    pause(PausedScript.Reason.STEP, null);
                }
            } finally {
                process.extendRunTime(System.nanoTime() - start);
            }
        }

        private boolean isTrue(final Breakpoint breakpoint) throws JanitorCompilerException, JanitorRuntimeException {
            Expression condition = conditions.get(breakpoint);
            if (condition == null) {
                condition = PausedScript.compile(process.getEnvironment(), breakpoint.getCondition());
                conditions.put(breakpoint, condition);
            }
            return JanitorSemantics.isTruthy(process.evaluateForDebugger(condition, closed));
        }

        @Override
        public void statementFailed(final @NotNull Location location, final @NotNull Throwable error) throws JanitorRuntimeException {
            if (!pauseOnErrors || closed.get() || process.isTerminated() || error instanceof JanitorAbortException || isReported(error)) {
                return;
            }
            reportedError = error;
            waitingWatchers().forEach(watcher -> watcher.reportedError = error); // it may pass them, too
            final long start = System.nanoTime();
            try {
                pause(PausedScript.Reason.ERROR, error);
            } finally {
                process.extendRunTime(System.nanoTime() - start);
            }
        }

        // on its way out, an error passes the statements around it, and can get wrapped
        private boolean isReported(final Throwable error) {
            for (Throwable at = error; at != null; at = at.getCause()) {
                if (at == reportedError) {
                    return true;
                }
            }
            return false;
        }

        private void pause(final PausedScript.Reason reason, final @Nullable Throwable error) throws JanitorRuntimeException {
            final PausedScript paused = new PausedScript(process, List.copyOf(calls), reason, error, pauseRequests);
            pausedScripts.add(paused);
            try {
                if (closed.get()) { // it may not have seen this script any more
                    return;
                }
                try {
                    listener.paused(paused);
                } catch (RuntimeException e) {
                    log.warn("the listener of the debugger failed, the script continues", e);
                    paused.resume();
                }
                mode = paused.waitForHost();
                stepDepth = calls.size();
                seenPauseRequests = paused.getSeenPauseRequests();
                // after a step, the next statement may be in the script that waits for this one to end
                for (final Watcher waiting : waitingWatchers()) {
                    waiting.mode = mode == Mode.RUN ? Mode.RUN : Mode.OVER;
                    waiting.stepDepth = waiting.calls.size();
                    waiting.seenPauseRequests = seenPauseRequests;
                }
            } finally {
                pausedScripts.remove(paused);
            }
            if (process.isTerminated() || process.isCancelled()) {
                throw new JanitorCancelledException(process);
            }
        }
    }

}
