// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.modules.os;

import com.eischet.janitor.api.metadata.ScriptType;
import com.eischet.janitor.api.Janitor;
import com.eischet.janitor.api.JanitorScriptProcess;
import com.eischet.janitor.api.errors.runtime.JanitorArgumentException;
import com.eischet.janitor.api.errors.runtime.JanitorNativeException;
import com.eischet.janitor.api.errors.runtime.JanitorRuntimeException;
import com.eischet.janitor.api.modules.JanitorModule;
import com.eischet.janitor.api.modules.JanitorModuleRegistration;
import com.eischet.janitor.api.types.JanitorObject;
import com.eischet.janitor.api.types.builtin.JInt;
import com.eischet.janitor.api.types.builtin.JList;
import com.eischet.janitor.api.types.builtin.JString;
import com.eischet.janitor.api.types.composed.JanitorComposed;
import com.eischet.janitor.api.types.dispatch.DispatchTable;
import com.eischet.janitor.api.types.functions.JCallArgs;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * Operating-system access for scripts: run arbitrary commands, read arbitrary environment variables.
 * <p>
 * This module is deliberately unrestricted, same as {@code files} (see
 * {@code com.eischet.janitor.modules.files.FilesModule} for the full rationale: other embedded/polyglot
 * runtimes gate whole capabilities behind explicit opt-in rather than restricting what a granted
 * capability can reach). It is privileged and only ever available to a script if the host application
 * explicitly registers it (never auto-registered); the host is responsible for not registering it for
 * untrusted scripts.
 */
public class OperatingSystemModule extends JanitorComposed<OperatingSystemModule> implements JanitorModule {

    public static final DispatchTable<OperatingSystemModule> dispatcher = new DispatchTable<>(OperatingSystemModule.class, OperatingSystemModule::new, false);

    static {
        dispatcher.setMetaData(com.eischet.janitor.api.Janitor.MetaData.HELP, "Access to the operating system.");
    }

    public static final JanitorModuleRegistration REGISTRATION = new JanitorModuleRegistration("os", OperatingSystemModule::new).withDispatcher(() -> OperatingSystemModule.dispatcher);

    static {
        dispatcher.addMethod("exec", OperatingSystemModule::exec)
            .setMetaData(Janitor.MetaData.HELP, "exec(command): Runs an operating system command, given as a string or as a list of program and arguments, waits for it to finish and returns its exit code; the output is discarded.")
                .setMetaData(Janitor.MetaData.RETURNS, ScriptType.INT);
        dispatcher.addMethod("getenv", OperatingSystemModule::getenv)
            .setMetaData(Janitor.MetaData.HELP, "getenv(name): Returns the value of the environment variable, or null if it is not set.")
                .setMetaData(Janitor.MetaData.RETURNS, ScriptType.STRING);
    }

    public OperatingSystemModule() {
        super(dispatcher);
    }

    /**
     * Script method {@code os.getenv(name)}: reads an environment variable.
     * @param process the running script process
     * @param arguments the call arguments
     * @return the value, or null if the variable is not set
     * @throws JanitorRuntimeException if the call arguments are invalid or the operation fails
     */
    public JanitorObject getenv(final JanitorScriptProcess process, final JCallArgs arguments) throws JanitorRuntimeException {
        arguments.require(1);
        final String name = arguments.getString(0).janitorGetHostValue();
        final String value = System.getenv(name);
        return process.getBuiltins().nullableString(value);
    }

    /**
     * Executes a command in the operating system.
     * @param process the JanitorScriptProcess
     * @param arguments the arguments to the command
     * @return the exit code of the command
     * @throws JanitorRuntimeException on errors
     */
    public JInt exec(final JanitorScriptProcess process, final JCallArgs arguments) throws JanitorRuntimeException {
        final JanitorObject cmd = arguments.require(1).get(0);
        try {
            if (cmd instanceof JString string) {
                final Process osProc = Runtime.getRuntime().exec(string.janitorGetHostValue());
                return waitFor(process, osProc);
            } else if (cmd instanceof JList list) {
                final List<String> callArgs = new ArrayList<>(list.size());
                for (final JanitorObject element : list) {
                    if (element instanceof JString str) {
                        callArgs.add(str.janitorGetHostValue());
                    } else {
                        callArgs.add(element.janitorToString());
                    }
                }
                final String[] args = callArgs.toArray(new String[0]);
                final Process osProc = Runtime.getRuntime().exec(args);
                return waitFor(process, osProc);
            } else {
                throw new JanitorArgumentException(process, "invalid arguments: expected string or list, got " + cmd);
            }
        } catch (Exception e) {
            throw new JanitorNativeException(process, "error executing command " + cmd, e);
        }
    }

    /**
     * Wait for a child process to finish, while draining its stdout/stderr in the background so
     * waitFor() can't deadlock: a child that writes more than the OS pipe buffer (~64 KB) to either
     * stream blocks on the write until someone reads it, and nothing here ever reads it otherwise --
     * we only care about the exit code, not the output.
     */
    private static JInt waitFor(final JanitorScriptProcess process, final Process osProc) throws InterruptedException {
        drainInBackground(osProc.getInputStream());
        drainInBackground(osProc.getErrorStream());
        final int result = osProc.waitFor();
        return process.getBuiltins().integer(result);
    }

    private static void drainInBackground(final InputStream stream) {
        final Thread drain = new Thread(() -> {
            try (stream) {
                stream.readAllBytes();
            } catch (IOException ignored) {
                // The process may have already exited, or the stream got closed concurrently --
                // either way there's nothing left to drain and nothing to act on here.
            }
        });
        drain.setDaemon(true);
        drain.start();
    }

}
