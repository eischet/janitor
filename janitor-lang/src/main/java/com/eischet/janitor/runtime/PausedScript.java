// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.runtime;

import com.eischet.janitor.api.JanitorEnvironment;
import com.eischet.janitor.api.errors.compiler.JanitorCompilerException;
import com.eischet.janitor.api.errors.runtime.JanitorNativeException;
import com.eischet.janitor.api.errors.runtime.JanitorRuntimeException;
import com.eischet.janitor.api.scopes.Location;
import com.eischet.janitor.api.scopes.Scope;
import com.eischet.janitor.api.scopes.ScriptSource;
import com.eischet.janitor.api.scopes.VariableScope;
import com.eischet.janitor.api.types.JanitorObject;
import com.eischet.janitor.api.types.builtin.JList;
import com.eischet.janitor.api.types.builtin.JMap;
import com.eischet.janitor.api.types.builtin.JSet;
import com.eischet.janitor.api.types.dispatch.HasDispatcher;
import com.eischet.janitor.api.types.functions.JCallable;
import com.eischet.janitor.compiler.CompilerError;
import com.eischet.janitor.compiler.JanitorCompiler;
import com.eischet.janitor.compiler.ast.expression.Expression;
import com.eischet.janitor.compiler.ast.statement.ExpressionStatement;
import com.eischet.janitor.compiler.ast.statement.Script;
import com.eischet.janitor.lang.JanitorParser;
import org.intellij.lang.annotations.Language;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.Unmodifiable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * A script that a {@link DebugSession} has paused. The host looks into it, and then continues it with one of
 * {@link #resume()}, {@link #stepInto()}, {@link #stepOver()}, {@link #stepOut()} or {@link #terminate()}.
 * <p>
 * All methods can be called from any thread. Whatever touches values of the script is done by the waiting thread of the
 * script, so that it sees the same transactions and thread-local data as the script; the caller waits for the result. Once
 * the script continues, these methods throw an {@link IllegalStateException}.
 * </p>
 */
public class PausedScript {

    /** Why a script paused. */
    public enum Reason {
        /** It reached a breakpoint. */
        BREAKPOINT,
        /** It completed a step. */
        STEP,
        /** An error occurred. */
        ERROR,
        /** The host asked for it with {@link DebugSession#pause()}. */
        REQUEST
    }

    /** Where a variable comes from. */
    public enum VariableKind {
        /** From the function itself, including its parameters and the blocks it is in. */
        LOCAL,
        /** From the functions around it. */
        CLOSURE,
        /** From the top level of the module that the function belongs to. */
        MODULE,
        /** From the top level of the script, or bound by the host. Built-in functions are left out. */
        GLOBAL
    }

    /**
     * One level of the call stack.
     */
    public static class Frame {
        private final int index;
        private final @NotNull String name;
        private final @NotNull Location location;

        /**
         * @param index 0 for the function that is executed right now, 1 for its caller, and so on
         * @param name the name of the function, or of the script for the last one
         * @param location the statement that is executed there
         */
        public Frame(final int index, final @NotNull String name, final @NotNull Location location) {
            this.index = index;
            this.name = name;
            this.location = location;
        }

        /**
         * @return 0 for the function that is executed right now, 1 for its caller, and so on
         */
        public int getIndex() {
            return index;
        }

        /**
         * @return the name of the function, or of the script for the last one
         */
        public @NotNull String getName() {
            return name;
        }

        /**
         * @return the statement that is executed there
         */
        public @NotNull Location getLocation() {
            return location;
        }

        @Override
        public boolean equals(final Object other) {
            if (this == other) {
                return true;
            }
            if (!(other instanceof Frame that)) {
                return false;
            }
            return index == that.index && Objects.equals(name, that.name) && Objects.equals(location, that.location);
        }

        @Override
        public int hashCode() {
            return Objects.hash(index, name, location);
        }

        @Override
        public String toString() {
            return "Frame[index=" + index + ", name=" + name + ", location=" + location + "]";
        }
    }

    private static final long CANCELLATION_CHECK_MILLIS = 100;

    private final RunningScriptProcess process;
    private final List<DebugSession.Call> calls; // the outermost first
    private final Reason reason;
    private final @Nullable Throwable error;
    private final List<Frame> stack;
    private final Thread scriptThread = Thread.currentThread();

    private final Object lock = new Object();
    private final BlockingQueue<FutureTask<?>> tasks = new LinkedBlockingQueue<>();
    private final List<Evaluation> evaluations = new ArrayList<>(); // not finished; guarded by the lock
    private final AtomicInteger pauseRequests; // of the session
    private int seenPauseRequests; // written before the continuation
    private volatile @Nullable DebugSession.Mode continuation = null; // written under the lock

    PausedScript(final RunningScriptProcess process, final List<DebugSession.Call> calls, final Reason reason, final @Nullable Throwable error, final AtomicInteger pauseRequests) {
        this.process = process;
        this.calls = calls;
        this.reason = reason;
        this.error = error;
        this.pauseRequests = pauseRequests;
        final List<Frame> frames = new ArrayList<>();
        for (int i = calls.size() - 1; i >= 0; i--) {
            final DebugSession.Call call = calls.get(i);
            frames.add(new Frame(frames.size(), call.name, Objects.requireNonNullElse(call.location, Location.builtin())));
        }
        this.stack = List.copyOf(frames);
    }

    /**
     * @return the name of the process
     */
    public @NotNull String getProcessName() {
        return process.getProcessName();
    }

    /**
     * @return why the script paused
     */
    public @NotNull Reason getReason() {
        return reason;
    }

    /**
     * @return the error that occurred or, at a breakpoint, why its condition could not be evaluated; null if there is none
     */
    public @Nullable Throwable getError() {
        return error;
    }

    /**
     * @return the statement that is executed next or, after an error, the one that failed
     */
    public @NotNull Location getLocation() {
        return stack.getFirst().getLocation();
    }

    /**
     * @return the call stack, beginning with the function that is executed right now
     */
    public @NotNull @Unmodifiable List<Frame> getStack() {
        return stack;
    }

    /**
     * @return true until the script continues
     */
    public boolean isPaused() {
        return continuation == null;
    }

    /** Continues until the next breakpoint. */
    public void resume() {
        proceed(DebugSession.Mode.RUN);
    }

    /** Continues to the next statement, which may be in a function that is called, or in a module that is imported. */
    public void stepInto() {
        proceed(DebugSession.Mode.INTO);
    }

    /** Continues to the next statement of the same function, or of its caller if the function ends. */
    public void stepOver() {
        proceed(DebugSession.Mode.OVER);
    }

    /** Continues to the next statement of the caller; at the top level of a module, that is the script that imports it. */
    public void stepOut() {
        proceed(DebugSession.Mode.OUT);
    }

    /** Ends the script with a {@code JanitorCancelledException}; other scripts with the same cancellation token continue. */
    public void terminate() {
        synchronized (lock) {
            if (continuation == null) {
                process.requestTermination();
                proceed(DebugSession.Mode.RUN);
            }
        }
    }

    // the first call wins; evaluations that are still running are cancelled, or else the script could not continue
    private void proceed(final DebugSession.Mode mode) {
        synchronized (lock) {
            if (continuation == null) {
                seenPauseRequests = pauseRequests.get();
                continuation = mode;
                evaluations.forEach(Evaluation::cancel);
                tasks.add(new FutureTask<>(() -> null)); // wakes up the script
            }
        }
    }

    /** On the thread of the script: works for the host until it continues the script, or cancels it. */
    @NotNull DebugSession.Mode waitForHost() {
        while (continuation == null) {
            if (process.isCancelled()) {
                proceed(DebugSession.Mode.RUN);
                break;
            }
            try {
                final FutureTask<?> task = tasks.poll(CANCELLATION_CHECK_MILLIS, TimeUnit.MILLISECONDS);
                if (task != null) {
                    task.run();
                }
            } catch (InterruptedException e) {
                // the host wants its thread back
                Thread.currentThread().interrupt();
                process.requestTermination();
                proceed(DebugSession.Mode.RUN);
            }
        }
        for (FutureTask<?> task = tasks.poll(); task != null; task = tasks.poll()) {
            task.cancel(false);
        }
        if (process.isTerminated()) {
            process.terminate();
        }
        return continuation;
    }

    /**
     * @return the number of requests to pause when the script was continued; later ones are meant for it, even if its thread
     * has not gone on yet
     */
    int getSeenPauseRequests() {
        return seenPauseRequests;
    }

    private <T> FutureTask<T> submit(final Callable<T> work) {
        final FutureTask<T> task = new FutureTask<>(work);
        if (Thread.currentThread() == scriptThread) {
            requirePaused();
            task.run();
        } else {
            synchronized (lock) {
                requirePaused();
                tasks.add(task);
            }
        }
        return task;
    }

    private void requirePaused() {
        if (continuation != null) {
            throw continued();
        }
    }

    private static IllegalStateException continued() {
        return new IllegalStateException("the script is not paused any more");
    }

    private <T> T get(final FutureTask<T> task) throws JanitorRuntimeException, InterruptedException {
        try {
            return task.get();
        } catch (java.util.concurrent.CancellationException e) {
            throw continued();
        } catch (ExecutionException e) {
            if (e.getCause() instanceof JanitorRuntimeException scriptError) {
                throw scriptError;
            }
            throw new JanitorNativeException(process, "the debugger failed", e.getCause());
        }
    }

    /**
     * Gets the variables that a function can see. Values that a value guard hides from the script are hidden here, too.
     * @param frame a level of the {@linkplain #getStack() call stack}
     * @return the variables by kind and name; kinds without variables are left out
     * @throws JanitorRuntimeException if a variable cannot be read
     * @throws InterruptedException if the calling thread is interrupted
     */
    public @NotNull @Unmodifiable Map<VariableKind, Map<String, JanitorObject>> getVariables(final @NotNull Frame frame) throws JanitorRuntimeException, InterruptedException {
        return get(submit(() -> readVariables(calls.size() - 1 - frame.getIndex())));
    }

    private Map<VariableKind, Map<String, JanitorObject>> readVariables(final int index) throws JanitorRuntimeException {
        final DebugSession.Call call = calls.get(index);
        final Scope main = process.getMainScope();
        final Scope builtin = process.getEnvironment().getBuiltinScope();
        final Map<VariableKind, Map<String, JanitorObject>> result = new EnumMap<>(VariableKind.class);

        final Map<String, JanitorObject> locals = new LinkedHashMap<>();
        for (Scope scope = innermostScope(index); scope != null && scope != main; scope = scope == call.scope ? null : scope.getParent()) {
            read(scope, locals);
        }
        final Map<String, JanitorObject> closure = new LinkedHashMap<>();
        Scope outer = call.closureScope;
        // the scope right below the built-in one is the top level of a module, unless it is the script's own
        while (outer != null && outer != main && outer != builtin && outer != call.moduleScope && outer.getParent() != builtin) {
            read(outer, closure);
            outer = outer instanceof VariableScope variables ? variables.getEnclosingScope() : outer.getParent();
        }
        final Map<String, JanitorObject> module = new LinkedHashMap<>();
        if (outer != null && outer != main && outer != builtin) {
            read(outer, module);
        }
        if (call.moduleScope != null && call.moduleScope != outer) {
            read(call.moduleScope, module);
        }
        final Map<String, JanitorObject> globals = new LinkedHashMap<>();
        for (Scope scope = main; scope != null && scope != builtin; scope = scope instanceof VariableScope variables ? variables.getEnclosingScope() : scope.getParent()) {
            read(scope, globals);
        }
        put(result, VariableKind.LOCAL, locals);
        put(result, VariableKind.CLOSURE, closure);
        put(result, VariableKind.MODULE, module);
        put(result, VariableKind.GLOBAL, globals);
        return Collections.unmodifiableMap(result);
    }

    private static void put(final Map<VariableKind, Map<String, JanitorObject>> result, final VariableKind kind, final Map<String, JanitorObject> variables) {
        if (!variables.isEmpty()) {
            result.put(kind, Collections.unmodifiableMap(variables));
        }
    }

    // where a caller is right now is where the function it called was entered
    private Scope innermostScope(final int index) {
        if (index == calls.size() - 1) {
            return process.getCurrentScope();
        }
        final DebugSession.Call called = calls.get(index + 1);
        final Scope below = called.scope.getParent();
        return called.moduleScope == null || below == null ? below : below.getParent();
    }

    // an inner variable hides an outer one of the same name
    private void read(final Scope scope, final Map<String, JanitorObject> variables) throws JanitorRuntimeException {
        for (final String name : scope.getNames()) {
            if (!variables.containsKey(name)) {
                final JanitorObject value = scope.get(process, name);
                if (value != null) {
                    variables.put(name, process.guard(value));
                }
            }
        }
    }

    /**
     * Gets what is inside a value: the elements of a list or set, the entries of a map, or the properties of an object, but not
     * its methods. Reading a property can run code of the host, e.g. to load data.
     * @param value a value of the script
     * @return the contents by name or index; empty if there is nothing inside
     * @throws JanitorRuntimeException if the contents cannot be read
     * @throws InterruptedException if the calling thread is interrupted
     */
    public @NotNull @Unmodifiable Map<String, JanitorObject> getContents(final @NotNull JanitorObject value) throws JanitorRuntimeException, InterruptedException {
        return get(submit(() -> {
            final Map<String, JanitorObject> result = new LinkedHashMap<>();
            final JanitorObject object = value.janitorUnpack();
            if (object instanceof JList list) {
                for (int i = 0; i < list.size(); i++) {
                    result.put(String.valueOf(i), process.guard(list.get(i)));
                }
            } else if (object instanceof JSet set) {
                int i = 0;
                for (final JanitorObject element : set.janitorGetHostValue()) {
                    result.put(String.valueOf(i++), process.guard(element));
                }
            } else if (object instanceof JMap map) {
                for (final Map.Entry<JanitorObject, JanitorObject> entry : map.janitorGetHostValue().entrySet()) {
                    result.put(entry.getKey().janitorToString(), process.guard(entry.getValue()));
                }
            } else if (object instanceof HasDispatcher<?> dispatched) {
                for (final String name : dispatched.getDispatcher().streamAttributeNames().distinct().toList()) {
                    final JanitorObject attribute = object.janitorGetAttribute(process, name, false);
                    if (attribute != null && !(attribute.janitorUnpack() instanceof JCallable)) {
                        result.put(name, process.guard(attribute.janitorUnpack()));
                    }
                }
            }
            return Collections.unmodifiableMap(result);
        }));
    }

    /**
     * @param value a value of the script
     * @return its text, as {@code print} shows it
     * @throws JanitorRuntimeException if the text cannot be created
     * @throws InterruptedException if the calling thread is interrupted
     */
    public @NotNull String getText(final @NotNull JanitorObject value) throws JanitorRuntimeException, InterruptedException {
        return get(submit(value::janitorToString));
    }

    /**
     * Evaluates an expression where the script is paused, with its variables and rights. The expression can call functions,
     * and whatever it changes stays changed. It does not count towards the limits of the script, breakpoints are off
     * meanwhile, and an error does not affect the script.
     * @param expression the expression
     * @return the evaluation, which may still be running
     * @throws JanitorCompilerException if this is not a valid expression
     */
    public @NotNull Evaluation evaluate(final @Language("Janitor") @NotNull String expression) throws JanitorCompilerException {
        final Evaluation evaluation = new Evaluation(compile(process.getEnvironment(), expression));
        synchronized (lock) {
            requirePaused();
            evaluations.add(evaluation);
        }
        evaluation.task = submit(evaluation::run);
        return evaluation;
    }

    /** An expression that is being evaluated in a paused script. */
    public class Evaluation {

        private final Expression expression;
        private final AtomicBoolean cancelled = new AtomicBoolean();
        private volatile FutureTask<JanitorObject> task;

        private Evaluation(final Expression expression) {
            this.expression = expression;
        }

        private JanitorObject run() throws JanitorRuntimeException {
            try {
                return process.evaluateForDebugger(expression, cancelled);
            } finally {
                synchronized (lock) {
                    evaluations.remove(this);
                }
            }
        }

        /**
         * Waits for the result.
         * @return the value of the expression
         * @throws JanitorRuntimeException if the expression failed or was cancelled
         * @throws InterruptedException if the calling thread is interrupted; the evaluation goes on
         */
        public @NotNull JanitorObject getResult() throws JanitorRuntimeException, InterruptedException {
            return get(task);
        }

        /** Cancels the evaluation, e.g. because it takes too long; the script stays paused. */
        public void cancel() {
            cancelled.set(true);
        }
    }

    static @NotNull Expression compile(final @NotNull JanitorEnvironment environment, final @NotNull String text) throws JanitorCompilerException {
        final JanitorANTLRErrorListener listener = new JanitorANTLRErrorListener(text);
        try {
            final JanitorParser.ScriptContext parsed = JanitorScript.parseScript(text, listener);
            if (listener.hasIssues()) {
                throw new JanitorCompilerException("invalid expression: " + String.join("\n  ", listener.getIssues()));
            }
            final Script script = JanitorCompiler.build(environment, new ScriptSource("debugger", text), parsed, text);
            if (script.getStatements().size() == 1 && script.getStatements().getFirst() instanceof ExpressionStatement statement) {
                return statement.getExpression();
            }
        } catch (CompilerError e) {
            throw new JanitorCompilerException(e);
        } catch (StackOverflowError e) {
            throw JanitorScript.tooDeeplyNested(e);
        }
        throw new JanitorCompilerException("not an expression: " + text);
    }

}
