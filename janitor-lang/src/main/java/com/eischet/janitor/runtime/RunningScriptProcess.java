// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.runtime;

import com.eischet.janitor.api.JanitorRuntime;
import com.eischet.janitor.api.JanitorScriptProcess;
import com.eischet.janitor.api.ScriptDebugger;
import com.eischet.janitor.api.errors.glue.JanitorControlFlowException;
import com.eischet.janitor.api.errors.runtime.JanitorCancelledException;
import com.eischet.janitor.api.errors.runtime.JanitorInstructionLimitExceededException;
import com.eischet.janitor.api.errors.runtime.JanitorInternalException;
import com.eischet.janitor.api.errors.runtime.JanitorRuntimeException;
import com.eischet.janitor.api.errors.runtime.JanitorTimeLimitExceededException;
import com.eischet.janitor.api.scopes.Location;
import com.eischet.janitor.api.scopes.VariableScope;
import com.eischet.janitor.api.types.JanitorObject;
import com.eischet.janitor.compiler.ast.expression.Expression;
import com.eischet.janitor.compiler.ast.statement.Script;
import com.eischet.janitor.compiler.ast.statement.controlflow.ReturnStatement;
import com.eischet.janitor.toolbox.json.api.JsonWriteOptions;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * A script process that is actually running a script, and counts the instructions that it executes.
 * Every instruction is checked against the instruction limit; the time limit and the cancellation token are only checked
 * every 1024 instructions, because reading the clock costs more than counting.
 */
public class RunningScriptProcess extends AbstractScriptProcess {

    private static final long ABORT_CHECK_MASK = 1023;
    private static final int MAX_OVERFLOWED_FINALLY_BLOCKS = 1000;

    private final Script script;
    private long instructionCounter = 0;
    private long maxInstructionCount = 0;
    private @Nullable Duration maxRunTime;
    private @Nullable Duration deadlineLimit = null; // the limit that the running deadline was started with
    private long deadline = 0;
    private @NotNull AtomicBoolean cancellation = new AtomicBoolean();
    private @NotNull JsonWriteOptions jsonWriteOptions;
    // once an abort was detected, check on every instruction, so that code which swallows the error cannot keep going
    private boolean aborting = false;
    private volatile boolean terminated = false;
    // set while the debugger evaluates an expression, which has no limits, but can be cancelled on its own
    private @Nullable AtomicBoolean evaluationCancellation = null;
    // for the debugger: the process that this one was started from, and the thread that runs the script
    private @Nullable RunningScriptProcess debugParent = null;
    private @Nullable Thread runThread = null;
    // finally blocks that ran out of stack, too, after a stack overflow; shared with the processes that take part in this one's limits
    private int @NotNull [] overflowedFinallyBlocks = {0};
    // the process whose limits also apply to this one
    private @Nullable RunningScriptProcess limitedBy = null;

    /**
     * @param runtime     the runtime
     * @param mainScope   the scope the script runs in
     * @param processName the name of the process, for messages
     * @param script      the script
     */
    public RunningScriptProcess(final JanitorRuntime runtime, final VariableScope mainScope, final @NotNull String processName, final Script script) {
        super(runtime, mainScope, processName);
        this.script = script;
        // every process starts with the environment's defaults; hosts can override them per run in the setup callback
        this.maxInstructionCount = runtime.getEnvironment().getMaxInstructionCount();
        this.maxRunTime = runtime.getEnvironment().getMaxRunTime();
        this.jsonWriteOptions = runtime.getEnvironment().getJsonWriteOptions();
    }

    @Override
    public void countInstruction() throws JanitorRuntimeException {
        countInstruction(this);
    }

    // running: the process that executes the instruction, for the error message
    private void countInstruction(final @NotNull RunningScriptProcess running) throws JanitorRuntimeException {
        ++instructionCounter;
        if (maxInstructionCount > 0 && instructionCounter > maxInstructionCount) {
            throw new JanitorInstructionLimitExceededException(running, maxInstructionCount);
        }
        if (aborting || (instructionCounter & ABORT_CHECK_MASK) == 0) {
            checkOwnAbort(running);
        }
        if (limitedBy != null) {
            limitedBy.countInstruction(running);
        }
    }

    @Override
    public void checkAbort() throws JanitorRuntimeException {
        for (RunningScriptProcess process = this; process != null; process = process.limitedBy) {
            process.checkOwnAbort(this);
        }
    }

    private void checkOwnAbort(final @NotNull RunningScriptProcess running) throws JanitorRuntimeException {
        if (evaluationCancellation != null) {
            if (evaluationCancellation.get() || isCancelled()) {
                throw new JanitorCancelledException(running);
            }
            return;
        }
        if (terminated || cancellation.get()) {
            aborting = true;
            throw new JanitorCancelledException(running);
        }
        // compare by difference, as the nanoTime() docs recommend, which also works when the values overflow
        if (deadlineLimit != null && System.nanoTime() - deadline >= 0) {
            aborting = true;
            throw new JanitorTimeLimitExceededException(running, deadlineLimit);
        }
    }

    /**
     * Tells if a finally block may run after a stack overflow. Every level of a recursion runs its own on the way out, and if they
     * recurse as well, their number doubles with each level, so that the script would practically never end. A few blocks
     * near the end of the stack always lack the room for what they do, so it takes many of them to stop this.
     * <p>If this returns true, call {@link #finallyAfterOverflowDone()} when the block has ended without another overflow.</p>
     * @return false if too many of these blocks have overflowed again
     */
    public boolean startFinallyAfterOverflow() {
        if (overflowedFinallyBlocks[0] >= MAX_OVERFLOWED_FINALLY_BLOCKS) {
            return false;
        }
        // counted before the block runs, because there may be no room left for it afterwards
        overflowedFinallyBlocks[0]++;
        return true;
    }

    /** A finally block that ran after a stack overflow has ended without another one. */
    public void finallyAfterOverflowDone() {
        overflowedFinallyBlocks[0]--;
    }

    @Override
    public void setMaxRunTime(final @Nullable Duration maxRunTime) {
        this.maxRunTime = maxRunTime;
    }

    @Override
    public @Nullable Duration getRemainingRunTime() {
        final Duration own = getOwnRemainingRunTime();
        final Duration inherited = limitedBy == null ? null : limitedBy.getRemainingRunTime();
        return own == null || inherited != null && inherited.compareTo(own) < 0 ? inherited : own;
    }

    private @Nullable Duration getOwnRemainingRunTime() {
        if (deadlineLimit == null || evaluationCancellation != null) {
            return null;
        }
        final long left = deadline - System.nanoTime();
        return left > 0 ? Duration.ofNanos(left) : Duration.ZERO;
    }

    /**
     * @return the maximum time that the script may run, or null or zero if there is no limit
     */
    public @Nullable Duration getMaxRunTime() {
        return maxRunTime;
    }

    @Override
    public @NotNull JsonWriteOptions getJsonWriteOptions() {
        return jsonWriteOptions;
    }

    @Override
    public void setJsonWriteOptions(final @NotNull JsonWriteOptions options) {
        this.jsonWriteOptions = Objects.requireNonNull(options, "options");
    }

    @Override
    public void setCancellation(final @NotNull AtomicBoolean token) {
        this.cancellation = token;
    }

    @Override
    public void cancel() {
        cancellation.set(true);
    }

    @Override
    public void inheritLimits(final @NotNull JanitorScriptProcess parent) {
        if (parent instanceof RunningScriptProcess running) {
            limitedBy = running;
            overflowedFinallyBlocks = running.overflowedFinallyBlocks;
            maxInstructionCount = 0;
            maxRunTime = null;
        }
    }

    @Override
    public void inheritMetaData(final @NotNull JanitorScriptProcess parent) {
        super.inheritMetaData(parent);
        // a template in an expression that the debugger evaluates belongs to that evaluation
        if (parent instanceof RunningScriptProcess running && running.evaluationCancellation != null && running.runThread == Thread.currentThread()) {
            startEvaluation(running.evaluationCancellation);
        }
    }

    @Override
    public void inheritDebugger(final @NotNull JanitorScriptProcess parent) {
        if (parent.getDebugger() != null && parent instanceof RunningScriptProcess running) {
            debugParent = running; // first, because the debugger looks at it
        }
        super.inheritDebugger(parent);
    }

    // the processes that wait for this one, because they started it on the same thread, beginning with this one
    @NotNull List<RunningScriptProcess> waitingChain() {
        final List<RunningScriptProcess> chain = new ArrayList<>();
        for (RunningScriptProcess process = this; process != null && (process == this || process.runThread == Thread.currentThread()); process = process.debugParent) {
            chain.add(process);
        }
        return chain;
    }

    /** For the debugger, on the script's thread: gives the script back the time that it spent in the debugger. */
    void extendRunTime(final long nanos) {
        for (final RunningScriptProcess process : waitingChain()) {
            process.deadline += nanos;
        }
    }

    /** For the debugger, on the script's thread: tells if the host cancelled the script while it was paused. */
    boolean isCancelled() {
        for (final RunningScriptProcess process : waitingChain()) {
            if (process.terminated || process.cancellation.get()) {
                return true;
            }
        }
        return false;
    }

    /** For the debugger, from any thread: asks for {@link #terminate()}, which the script's thread then does. */
    void requestTermination() {
        terminated = true;
    }

    boolean isTerminated() {
        return terminated;
    }

    /** For the debugger, on the script's thread: ends this run, but no others that share its cancellation token. */
    void terminate() {
        for (final RunningScriptProcess process : waitingChain()) {
            process.terminated = true;
            process.aborting = true;
        }
    }

    // no limits, but every instruction checks if the evaluation was cancelled
    private void startEvaluation(final @NotNull AtomicBoolean cancelled) {
        evaluationCancellation = cancelled;
        maxInstructionCount = 0;
        aborting = true;
    }

    /**
     * For the debugger, on the script's thread: evaluates an expression where the script is right now. It sees the same
     * variables as the script there, does not count towards its limits, and is not debugged itself.
     */
    @NotNull JanitorObject evaluateForDebugger(final @NotNull Expression expression, final @NotNull AtomicBoolean cancelled) throws JanitorRuntimeException {
        final ScriptDebugger debugger = getDebugger();
        final ScriptDebugger.Hooks hooks = getDebugHooks();
        final JanitorObject result = getScriptResult();
        final Location location = getCurrentLocation();
        final long instructions = instructionCounter;
        final long maxInstructions = maxInstructionCount;
        final boolean wasAborting = aborting;
        final RunningScriptProcess wasLimitedBy = limitedBy;
        restoreDebugger(null, null);
        startEvaluation(cancelled);
        limitedBy = null;
        try {
            return guard(expression.evaluate(this).janitorUnpack());
        } finally {
            evaluationCancellation = null;
            instructionCounter = instructions;
            maxInstructionCount = maxInstructions;
            aborting = wasAborting;
            limitedBy = wasLimitedBy;
            restoreDebugger(debugger, hooks);
            setScriptResult(result);
            setCurrentLocation(location);
        }
    }

    /**
     * @return the number of instructions executed so far
     */
    public long getInstructionCounter() {
        return instructionCounter;
    }

    /**
     * @return the maximum number of instructions that the script may execute, or 0 if there is no limit
     */
    public long getMaxInstructionCount() {
        return maxInstructionCount;
    }

    @Override
    public void setMaxInstructionCount(final long maxInstructionCount) {
        this.maxInstructionCount = maxInstructionCount;
    }

    @Override
    public void warn(String warning) {
        getRuntime().warn(warning);
    }

    /**
     * Starts the clock of the {@linkplain #setMaxRunTime run time limit}. {@link #run()} does this itself; a host that executes
     * the script in another way, e.g. a REPL, calls it before it does.
     */
    public void startRunTimeLimit() {
        runThread = Thread.currentThread();
        if (maxRunTime != null && maxRunTime.isPositive()) {
            deadline = System.nanoTime() + maxRunTime.toNanos();
            deadlineLimit = maxRunTime;
        }
    }

    /**
     * Runs the script.
     * @return the result of the script, i.e. the value that it returned or its last value
     * @throws JanitorRuntimeException if the script fails
     */
    public @NotNull JanitorObject run() throws JanitorRuntimeException {
        // the clock starts here, so that the host's setup callback does not count
        startRunTimeLimit();
        try {
            script.execute(this);
            return getScriptResult();
        } catch (ReturnStatement.Return e) {
            return e.getValue();
        } catch (JanitorControlFlowException e) {
            throw new JanitorInternalException(this, "invalid control flow: exited script at top level", e);
        } catch (StackOverflowError e) {
            throw stackOverflow(this, getMainScope(), e);
        } finally {
            getMainScope().janitorLeaveScope();
            processCleanups();
        }
    }


    @Override
    public String getSource() {
        return script.getSource();
    }

}
