// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.api;

import com.eischet.janitor.api.errors.runtime.JanitorPermissionException;
import com.eischet.janitor.api.errors.runtime.JanitorRuntimeException;
import com.eischet.janitor.api.i18n.JanitorFormatting;
import com.eischet.janitor.api.metadata.MetaDataKey;
import com.eischet.janitor.api.metadata.MetaDataMap;
import com.eischet.janitor.api.scopes.Location;
import com.eischet.janitor.api.scopes.ScopedVariable;
import com.eischet.janitor.api.scopes.VariableScope;
import com.eischet.janitor.api.scopes.Scope;
import com.eischet.janitor.api.types.BuiltinTypes;
import com.eischet.janitor.api.types.JanitorCleanupRequired;
import com.eischet.janitor.api.types.JanitorObject;
import com.eischet.janitor.api.types.builtin.JString;
import com.eischet.janitor.api.types.composed.JanitorAware;
import com.eischet.janitor.api.types.functions.JCallArgs;
import com.eischet.janitor.api.types.functions.JCallable;
import com.eischet.janitor.toolbox.json.api.JsonException;
import com.eischet.janitor.toolbox.json.api.JsonWriteOptions;
import com.eischet.janitor.toolbox.json.api.JsonWriter;
import org.intellij.lang.annotations.Language;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.time.ZoneId;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;

/**
 * Represents a running script.
 * This is used mainly by the interpreter to actually run the script, but also by host code that needs to interact with a script
 * or do things for the script which require access to the interpreter's internals. In the latter context, this interface can
 * be seen as a "handle" to the interpreter.
 */
public interface JanitorScriptProcess {

    /**
     * Emit a warning.
     * <p>
     * This is meant to be implemented by client code. Typically, this will log a warning level message.
     * </p>
     *
     * @param warning the warning
     */
    void warn(final String warning);

    /**
     * Returns a name for the process.
     *
     * @return a name for the process
     */
    @NotNull String getProcessName();

    /**
     * Retrieve the source code, if available, of the currently running script's main module.
     *
     * @return source code
     */
    @Nullable String getSource();

    /**
     * @return the scope of the main script
     */
    VariableScope getMainScope();

    @NotNull VariableScope getCurrentScope();

    /**
     * @return the runtime that this process runs in
     */
    JanitorRuntime getRuntime();

    /**
     * Gets host-defined meta-data of this process or, if it has no value of its own, of the {@link #getEnvironment() environment}.
     * Scripts cannot access it.
     * @param key the key
     * @param <K> the type of the value
     * @return the value, or null if there is none
     */
    <K> @Nullable K getMetaData(final @NotNull MetaDataKey<K> key);

    /**
     * Stores host-defined meta-data on this process only. It takes precedence over a value in the environment;
     * other processes, including those started from this one, do not see it.
     * @param key the key
     * @param value the value, or null to remove this process's own entry, which makes the environment's value visible again
     * @param <K> the type of the value
     */
    <K> void setMetaData(final @NotNull MetaDataKey<K> key, final @Nullable K value);

    /**
     * Copies this process's own meta-data, without the values of the environment.
     * @return a new map, which is not connected to this process
     */
    @NotNull MetaDataMap copyMetaData();

    /**
     * Takes over the parent's own meta-data, replacing this process's values for the same keys, and the parent's
     * {@linkplain #setValueGuard value guard} and {@linkplain #setDebugger debugger}, if it has them. A new process does not
     * inherit anything by itself: whoever starts a script on behalf of another one decides, usually in the setup callback
     * of the run method. This is a one-time copy: later changes to either process do not reach the other, and the parent
     * may already have ended.
     * @param parent the process to inherit from
     */
    void inheritMetaData(final @NotNull JanitorScriptProcess parent);

    /**
     * Refuses to go on unless the meta-data says so: hosts call this at the start of a script method, like
     * {@code arguments.require(...)}, to reserve the method for processes with a certain right.
     * A missing value counts as false; a false on this process overrides a true in the environment.
     * @param key the key of the right
     * @throws JanitorPermissionException if the value of the key is not true
     */
    default void require(final @NotNull MetaDataKey<Boolean> key) throws JanitorPermissionException {
        if (!Boolean.TRUE.equals(getMetaData(key))) {
            throw new JanitorPermissionException(this, "requires " + key.getName());
        }
    }

    /**
     * Sets a guard that sees every value the script obtains from a variable, a member, a method call, a function call or
     * an index, and decides what the script gets instead. Hosts set it in the setup callback of the run method, for
     * scripts that may only see part of the data they can reach. Without a guard, which is the default, nothing is checked.
     * @param guard the guard, or null for none
     */
    void setValueGuard(final @Nullable ValueGuard guard);

    /**
     * @return the guard of this process, or null if it has none
     */
    @Nullable ValueGuard getValueGuard();

    /**
     * Passes a value through the {@linkplain #setValueGuard guard} of this process; the interpreter calls this.
     * @param value the value the script is about to obtain
     * @return what the script gets to see; the value itself if there is no guard
     * @throws JanitorRuntimeException if the guard refuses
     */
    @NotNull JanitorObject guard(final @NotNull JanitorObject value) throws JanitorRuntimeException;

    /**
     * Sets a debugger that watches this process. Hosts set it in the setup callback of the run method, before the script
     * starts.
     * @param debugger the debugger, or null for none
     */
    void setDebugger(final @Nullable ScriptDebugger debugger);

    /**
     * @return the debugger of this process, or null if it has none
     */
    @Nullable ScriptDebugger getDebugger();

    /**
     * @return what the interpreter reports to while the script runs, or null if there is no debugger
     */
    @Nullable ScriptDebugger.Hooks getDebugHooks();

    /**
     * Enters a block of code, which gets its own scope.
     * @param location the location of the block, or null for anonymous blocks
     */
    void enterBlock(final Location location);

    /** Leaves the block that was entered last. */
    void exitBlock();

    /**
     * Finds the scope that defines a variable.
     * @param id the name of the variable
     * @return the variable's value together with the scope that it was found in, or null if no scope defines it
     */
    @Nullable ScopedVariable lookupScopedVar(String id);

    /**
     * @return the location in the source code that is currently executed
     */
    Location getCurrentLocation();

    /**
     * Sets the location in the source code that is currently executed.
     * @param ip the location
     */
    void setCurrentLocation(Location ip);

    /**
     * @return the result of the script so far
     */
    JanitorObject getScriptResult();

    /**
     * Sets the result of the script.
     * @param scriptResult the result
     */
    void setScriptResult(JanitorObject scriptResult);

    /**
     * Emits a trace message, if tracing is enabled.
     * @param traceMessageSupplier supplies the message; it is only called if the message is needed
     */
    default void trace(Supplier<String> traceMessageSupplier) {
        getRuntime().trace(traceMessageSupplier);
    }

    /**
     * @return the locations of the calls that led to the current location
     */
    List<Location> getStackTrace();

    /**
     * Makes a module scope the current module scope.
     * @param moduleScope the scope
     */
    void pushModuleScope(Scope moduleScope);

    /**
     * Removes a module scope that was pushed earlier.
     * @param moduleScope the scope
     */
    void popModuleScope(Scope moduleScope);

    /**
     * Makes a closure scope available for lookups.
     * @param closureScope the scope
     */
    void pushClosureScope(Scope closureScope);

    /**
     * Removes a closure scope that was pushed earlier.
     * @param closureScope the scope
     */
    void popClosureScope(Scope closureScope);

    /**
     * Looks up a variable by name, starting in the current scope.
     * @param text the name of the variable
     * @return the value, or null if there is no such variable
     */
    JanitorObject lookup(String text);

    /**
     * Expand a template with arguments.
     *
     * @param template  the template to expand
     * @param arguments the arguments to expand with
     * @return the expanded template
     * @throws JanitorRuntimeException on errors
     */
    JString expandTemplate(JString template, JCallArgs arguments) throws JanitorRuntimeException;

    /**
     * Runs the script.
     * @return the result of the script
     * @throws JanitorRuntimeException if the script fails
     */
    @NotNull
    JanitorObject run() throws JanitorRuntimeException;

    /**
     * @return the environment of the runtime
     */
    @NotNull
    default JanitorEnvironment getEnvironment() {
        return getRuntime().getEnvironment();
    }

    /**
     * @return the built-in types of the environment
     */
    @NotNull
    default BuiltinTypes getBuiltins() {
        return getEnvironment().getBuiltinTypes();
    }

    /**
     * @return the formatting rules of the environment
     */
    @NotNull
    default JanitorFormatting getFormatting() {
        return getEnvironment().getFormatting();
    }

    /**
     * Run script code without throwing a script runtime exception on errors.
     * The environment may report an exception, but it may not throw.
     *
     * @param title a name for the protected code block, shown in an exception report
     * @param call  the code to execute
     */
    default void protect(final String title, ProtectedCall call) {
        getRuntime().protect(title, call);
    }

    /**
     * When scripts create objects that should be cleaned up after a script terminates, this method receives them.
     *
     * @param cleanable the object to clean up
     */
    void registerCleanable(JanitorCleanupRequired cleanable);

    /**
     * Internal method to count the number of instructions executed.
     *
     * @throws JanitorRuntimeException when exceeded
     */
    void countInstruction() throws JanitorRuntimeException;

    /**
     * Limits the number of instructions that the script may execute.
     * @param maxInstructionCount the maximum number, or 0 for no limit
     */
    void setMaxInstructionCount(final long maxInstructionCount);

    /**
     * Limits the time that the script may run. The clock starts when the script starts, not when the process is created,
     * and is checked every few instructions; a script that exceeds it ends with a {@code JanitorTimeLimitExceededException}.
     * @param maxRunTime the maximum run time, or null or zero for no limit
     */
    void setMaxRunTime(final @Nullable Duration maxRunTime);

    /**
     * The time that the running script may still take before it exceeds its {@linkplain #setMaxRunTime run time limit}. Native
     * methods that block, e.g. a database query, cannot be stopped by that limit; they derive their own timeout from this value.
     * @return the remaining time, zero once the limit is reached, or null if the script runs without a limit
     */
    default @Nullable Duration getRemainingRunTime() {
        return null;
    }

    /**
     * The options for JSON that the script creates, e.g. with {@code toJson()} or as a request body.
     * Every process starts with {@link JanitorEnvironment#getJsonWriteOptions()}.
     * @return the options
     */
    @NotNull JsonWriteOptions getJsonWriteOptions();

    /**
     * Sets the options for JSON that the script creates, overriding the environment's default for this run,
     * e.g. {@code JsonWriteOptions.COMPACT.withOmitConfidential(true)}.
     * @param options the options
     */
    void setJsonWriteOptions(final @NotNull JsonWriteOptions options);

    /**
     * Writes JSON for the script, with this process's {@link #getJsonWriteOptions() options}.
     * @param writer writes the content
     * @return the JSON text
     * @throws JsonException on errors
     */
    default @NotNull @Language("JSON") String writeJson(final @NotNull JsonWriter writer) throws JsonException {
        return getEnvironment().getJsonStreams().write(getJsonWriteOptions(), writer);
    }

    /**
     * Shares a cancellation token with the host: when the host sets it to true, from any thread, the script ends with a
     * {@code JanitorCancelledException}. One token can cancel several runs at once.
     * Without this call, every process has a token of its own, which {@link #cancel()} sets.
     * @param token the cancellation token
     */
    void setCancellation(final @NotNull AtomicBoolean token);

    /**
     * The time zone of this run: what {@code @now} and {@code @today} are, and how datetimes are converted to and from points in
     * time ({@code epoch}, {@code formatAtTimezone}).
     * @return the time zone; that of the {@link JanitorEnvironment#getZoneId() environment} unless the host set another one
     */
    default @NotNull ZoneId getZoneId() {
        return getEnvironment().getZoneId();
    }

    /**
     * Sets the time zone of this run, e.g. that of the user it runs for. Call it in the setup callback, before the script runs.
     * Scripts cannot change it. Datetimes that exist already keep their values.
     * @param zoneId the time zone, or null for that of the environment
     */
    default void setZoneId(final @Nullable ZoneId zoneId) {
        throw new UnsupportedOperationException("this process has no time zone of its own");
    }

    /**
     * Makes this process part of another one's run: its instructions, its run time and a cancellation count for the parent, too, and
     * whichever of the parent's limits is reached ends both. The environment's default limits do not apply to this process anymore,
     * because the parent has them, or has its own instead; limits that are set after this call apply in addition. Call this in
     * the setup callback of a script that runs on behalf of another one, on the same thread, e.g. of a module that is imported.
     * @param parent the process that waits for this one
     */
    default void inheritLimits(final @NotNull JanitorScriptProcess parent) {
    }

    /**
     * Lets the debugger of another process watch this one, too, if that process has one. {@link #inheritMetaData} includes this;
     * call it on its own, in the setup callback, for a script that must not get the meta-data, e.g. a module that is imported.
     * @param parent the process that starts this one
     */
    default void inheritDebugger(final @NotNull JanitorScriptProcess parent) {
        if (parent.getDebugger() != null) {
            setDebugger(parent.getDebugger());
        }
    }

    /**
     * Cancels the script by setting its cancellation token; may be called from any thread.
     * The script notices this within a few instructions and ends with a {@code JanitorCancelledException}.
     */
    void cancel();

    /**
     * Throws if the script was cancelled or exceeded its time limit. The interpreter checks this every few instructions;
     * native code that runs for a long time, such as a module method, can call it in between to end early.
     * @throws JanitorRuntimeException a {@code JanitorAbortException} when the script must end
     */
    void checkAbort() throws JanitorRuntimeException;

    /**
     * Binds a global variable of the script, before it runs. This is what hosts call in the callback of
     * {@code RunnableScript.run(...)}; it binds in the {@link #getMainScope() main scope}.
     *
     * @param variableName the variable name
     * @param variable     the value
     * @return this process, for chained calls
     */
    default JanitorScriptProcess bind(final String variableName, final JanitorObject variable) {
        getMainScope().bind(variableName, variable);
        return this;
    }

    /**
     * Binds a global string variable of the script, before it runs.
     *
     * @param variableName the variable name
     * @param variable     the value
     * @return this process, for chained calls
     */
    default JanitorScriptProcess bind(final String variableName, final String variable) {
        getMainScope().bind(variableName, variable);
        return this;
    }

    /**
     * Binds a global integer variable of the script, before it runs.
     *
     * @param variableName the variable name
     * @param variable     the value
     * @return this process, for chained calls
     */
    default JanitorScriptProcess bind(final String variableName, final long variable) {
        getMainScope().bind(variableName, variable);
        return this;
    }

    /**
     * Binds a global integer variable of the script, before it runs.
     *
     * @param variableName the variable name
     * @param variable     the value
     * @return this process, for chained calls
     */
    default JanitorScriptProcess bind(final String variableName, final int variable) {
        getMainScope().bind(variableName, variable);
        return this;
    }

    /**
     * Binds a global boolean variable of the script, before it runs.
     *
     * @param variableName the variable name
     * @param variable     the value
     * @return this process, for chained calls
     */
    default JanitorScriptProcess bind(final String variableName, final boolean variable) {
        getMainScope().bind(variableName, variable);
        return this;
    }

    /**
     * Binds a global variable of the script, before it runs, from a host object that knows its Janitor equivalent.
     *
     * @param variableName the variable name
     * @param variable     the value
     * @return this process, for chained calls
     */
    default JanitorScriptProcess bind(final String variableName, final JanitorAware variable) {
        getMainScope().bind(variableName, variable);
        return this;
    }

    /**
     * Binds a global function of the script, before it runs.
     *
     * @param functionName the function name
     * @param function     the function
     * @return this process, for chained calls
     */
    default JanitorScriptProcess bindF(final String functionName, final JCallable function) {
        getMainScope().bindF(functionName, function);
        return this;
    }

    /**
     * Binds a global function of the script with a HELP text, before it runs.
     *
     * @param functionName the function name
     * @param help         the HELP text, starting with the call form, e.g. "send(text): Sends the text."
     * @param function     the function
     * @return this process, for chained calls
     */
    default JanitorScriptProcess bindF(final String functionName, final @Nullable String help, final JCallable function) {
        getMainScope().bindF(functionName, help, function);
        return this;
    }

    @FunctionalInterface
    interface ProtectedCall {
        /**
         * Runs the protected code.
         * @throws JanitorRuntimeException if the code fails
         */
        void call() throws JanitorRuntimeException;
    }

}
