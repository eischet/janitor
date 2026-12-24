// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.standalone.repl;

import com.eischet.janitor.api.*;
import com.eischet.janitor.api.errors.compiler.JanitorCompilerException;
import com.eischet.janitor.api.errors.runtime.JanitorRuntimeException;
import com.eischet.janitor.api.scopes.VariableScope;
import com.eischet.janitor.api.types.JanitorObject;
import com.eischet.janitor.api.types.builtin.JNull;
import com.eischet.janitor.api.types.functions.JCallArgs;
import com.eischet.janitor.docusign.DocusignModule;
import com.eischet.janitor.env.JanitorDefaultEnvironment;
import com.eischet.janitor.modules.common.JanitorModulesCommon;
import com.eischet.janitor.modules.commonmark.CommonMarkModule;
import com.eischet.janitor.modules.enet.EnetModule;
import com.eischet.janitor.modules.hue.HueModule;
import com.eischet.janitor.modules.janitor.JanitorInternalsModule;
import com.eischet.janitor.modules.mcp.McpModule;
import com.eischet.janitor.modules.msgraph.MsGraphModule;
import com.eischet.janitor.modules.mustang.MustangModule;
import com.eischet.janitor.modules.excel.ExcelModule;
import com.eischet.janitor.modules.pdf.PdfModule;
import com.eischet.janitor.modules.word.WordModule;
import com.eischet.janitor.repl.ConsoleReplIO;
import com.eischet.janitor.repl.JanitorRepl;
import com.eischet.janitor.repl.ReplIO;
import com.eischet.janitor.runtime.BaseRuntime;
import com.eischet.janitor.runtime.JanitorFormattingLocale;
import com.eischet.janitor.version.Revision;
import org.jetbrains.annotations.Nullable;
import org.jline.reader.EndOfFileException;
import org.jline.reader.LineReader;
import org.jline.reader.LineReaderBuilder;
import org.jline.terminal.Terminal;
import org.jline.terminal.TerminalBuilder;

import java.io.IOException;
import java.io.PrintStream;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * Standalone launcher: "janitor" (or "janitor.exe" via install4j).
 * <p>
 * Command line handling mirrors java/python: {@code janitor [options] [script.janitor [script-args...]]}.
 * Without a script file, it starts an interactive REPL (jline-based by default, or a plain console with
 * -p). Options (-v, -p, -i, -h/--help) only apply when they appear before the script file; everything
 * after the script file is passed straight through to the script as janitor.args, not interpreted here.
 * <p>
 * -i mirrors "python -i script.py": run the script, then drop into the interactive shell with the
 * script's top-level scope (variables, imports, function defs, ...) still in place, instead of exiting.
 * -q suppresses the welcome banner even for a plain interactive shell; -V prints the revision and exits.
 */
public class JanitorStandaloneRepl {


    /**
     * Starts the launcher.
     * @param args the command line arguments
     */
    public static void main(String[] args) {
        final ReplCommandLine cli = ReplCommandLine.parse(args);
        if (cli.getError() != null) {
            System.err.println(cli.getError());
            printUsage(System.err);
            System.exit(2);
            return;
        }
        if (cli.isHelpRequested()) {
            printUsage(System.out);
            return;
        }
        if (cli.isVersionRequested()) {
            System.out.println(Revision.REVISION);
            return;
        }

        JanitorInternalsModule.host = JanitorInternalsModule.HOST_STANDALONE;
        JanitorInternalsModule.args = cli.getScriptArgs().toArray(new String[0]);

        final JanitorEnvironment env = createEnvironment(FileModuleResolver.defaultSearchPath(
                cli.getModuleDirectories().stream().map(Path::of).toList(),
                System.getenv(FileModuleResolver.SEARCH_PATH_VARIABLE),
                Path.of(System.getProperty("user.home"))));
        Janitor.setUserProvider(() -> env);

        final boolean ranAScript = cli.getScriptFile() != null;
        VariableScope seedScope = null;
        if (ranAScript) {
            seedScope = runScriptFile(env, Path.of(cli.getScriptFile()), cli.isVerbose(), cli.isInteractive());
            if (!cli.isInteractive()) {
                return; // runScriptFile() already exited(1) on failure; on success, we're simply done
            }
        }

        final boolean suppressBanner = ranAScript || cli.isQuiet();
        if (cli.isPlain()) {
            runPlainConsole(env, cli.isVerbose(), seedScope, suppressBanner);
        } else {
            try {
                runJlineConsole(env, cli.isVerbose(), seedScope, suppressBanner);
            } catch (EndOfFileException e) {
                System.out.println();
            } catch (IOException e) {
                e.printStackTrace(System.err);
            }
        }
    }

    private static void printUsage(final PrintStream out) {
        out.println("""
                Usage: janitor [options] [script.janitor [script-args...]]

                Without a script file, starts an interactive REPL.

                Options (must appear before the script file, if any):
                  -v            verbose output
                  -p            use a plain console instead of the jline-based one
                  -i            after running the script, drop into an interactive shell that
                                retains the script's scope, instead of exiting
                  -q            suppress the welcome banner, even for a plain interactive shell
                  -I <dir>      search <dir> for modules imported by name, e.g. import "foo" as foo;
                                (repeatable; searched before JANITOR_PATH and ~/.janitor/modules,
                                in that order). import "./foo" as foo; loads foo.janitor next to
                                the importing script.
                  -h, --help    show this help and exit
                  -V, --version print the interpreter revision and exit

                Arguments after the script file are passed to the script (see janitor.args).""");
    }

    /**
     * Runs a script file, the way "java SomeClass args..." or "python script.py args..." run a program:
     * compile the file, run it once, print any uncaught error to stderr.
     * <p>
     * Without -i (interactive == false), this exits the process with a non-zero status on failure, and
     * returns null (the caller is expected to exit right after, on success too).
     * <p>
     * With -i, this never exits: on success it returns the script's resulting top-level scope, ready to
     * be merged into an interactive shell; on failure (matching "python -i", which still drops you into
     * a shell after a failed script) it also returns null, but the caller still starts an interactive
     * shell -- just with a fresh scope, since a script that failed mid-run doesn't hand back one.
     */
    static @Nullable VariableScope runScriptFile(final JanitorEnvironment env, final Path scriptPath, final boolean verbose, final boolean interactive) {
        if (!Files.exists(scriptPath)) {
            System.err.println("Script file does not exist: " + scriptPath);
            System.exit(1);
            return null;
        }
        final BaseRuntime runtime = createStdoutRuntime(env);
        try {
            final String source = Files.readString(scriptPath, StandardCharsets.UTF_8);
            final RunnableScript script = runtime.compile(scriptPath.getFileName().toString(), source, scriptPath.toAbsolutePath().normalize().toString());
            if (interactive) {
                return script.runAndKeepGlobals(runtime).getScope();
            } else {
                script.run(runtime, globals -> {
                });
                return null;
            }
        } catch (IOException e) {
            System.err.println("Error reading script file '" + scriptPath + "': " + e.getMessage());
            if (!interactive) {
                System.exit(1);
            }
        } catch (JanitorCompilerException | JanitorRuntimeException e) {
            System.err.println("Error: " + e.getMessage());
            if (verbose) {
                e.printStackTrace(System.err);
            }
            if (!interactive) {
                System.exit(1);
            }
        }
        return null;
    }

    /**
     * Sets up an environment with all the modules the standalone REPL/launcher offers, shared by the
     * jline console, the plain console, and non-interactive script execution, with modules from files
     * ({@code import "./foo" as foo;}) found as {@link FileModuleResolver} describes it.
     *
     * @param moduleSearchPath the directories for imports that are neither relative nor absolute
     */
    static JanitorEnvironment createEnvironment(final List<Path> moduleSearchPath) {
        final JanitorEnvironment env = createEnvironment();
        env.addModuleResolver(new FileModuleResolver(moduleSearchPath));
        return env;
    }

    /**
     * Sets up an environment with all the modules the standalone REPL/launcher offers, without modules from files.
     */
    static JanitorEnvironment createEnvironment() {
        final JanitorEnvironment env = new JanitorDefaultEnvironment(new JanitorFormattingLocale(Locale.getDefault())) {
            @Override
            public void warn(final String message) {
                System.err.println(message);
            }
        };

        JanitorModulesCommon.registerCommonModules(env, true);

        // these are not included in "common" because they bring additional dependencies:
        env.addModule(CommonMarkModule.REGISTRATION);
        env.addModule(MustangModule.REGISTRATION);
        env.addModule(DocusignModule.REGISTRATION);
        env.addModule(MsGraphModule.REGISTRATION);
        env.addModule(McpModule.REGISTRATION);
        env.addModule(HueModule.REGISTRATION);
        env.addModule(EnetModule.REGISTRATION);
        env.addModule(PdfModule.REGISTRATION);
        env.addModule(ExcelModule.REGISTRATION);
        env.addModule(WordModule.REGISTRATION);

        return env;
    }

    /**
     * A runtime whose print() goes straight to System.out, separating its arguments with a space, for the plain console and script execution.
     */
    static BaseRuntime createStdoutRuntime(final JanitorEnvironment env) {
        return new BaseRuntime(env) {
            @Override
            public JanitorObject print(final JanitorScriptProcess process, final JCallArgs args) {
                System.out.println(args.getList().stream().map(JanitorObject::janitorToString).collect(Collectors.joining(" ")));
                return JNull.NULL;
            }
        };
    }

    /**
     * Runs the interactive shell on a terminal with line editing and history.
     * @param env the environment
     * @param verbose true to show diagnostics
     * @param seedScope a scope with variables to start with, or null
     * @param suppressBanner true to skip the welcome banner
     * @throws IOException if the terminal cannot be set up
     */
    protected static void runJlineConsole(final JanitorEnvironment env, final boolean verbose, final @Nullable VariableScope seedScope, final boolean suppressBanner) throws IOException {

        final Terminal terminal = TerminalBuilder.builder().system(true).build();
        // Without DISABLE_EVENT_EXPANSION, JLine treats '\' as its own escape character and removes it from the line, so
        // escape sequences in string literals never reach Janitor: a unicode escape for the letter a-umlaut arrived as "u00e4",
        // and "a\tb" as "atb".
        final LineReader reader = LineReaderBuilder.builder()
                .terminal(terminal)
                .option(LineReader.Option.DISABLE_EVENT_EXPANSION, true)
                .build();
        final PrintWriter writer = terminal.writer();

        JanitorRuntime runtime = new BaseRuntime(env) {
            @Override
            public JanitorObject print(final JanitorScriptProcess process, final JCallArgs args) {
                writer.println(args.getList().stream().map(JanitorObject::janitorToString).collect(Collectors.joining(" ")));
                return JNull.NULL;
            }
        };
        final ReplIO io = new ReplIO() {
            @Override
            public String readLine(final String prompt) throws IOException {
                return reader.readLine(prompt);
            }

            @Override
            public void print(final String text) {
                writer.print(text);
            }

            @Override
            public void println(final String text) {
                writer.println(text);
            }

            @Override
            public void error(final String text) {
                System.err.println(text);
            }

            @Override
            public void exception(final Exception e) {
                System.out.println("Error: " + e.getMessage());
                if (shouldPrintStackTrace(e)) {
                    e.printStackTrace(System.err);
                }
            }

            @Override
            public void verbose(final String text) {
                if (verbose) {
                    System.out.println("| " + text);
                }
            }
        };
        JanitorRepl repl = new JanitorRepl(runtime, io);
        seedRepl(repl, seedScope, suppressBanner);
        try {
            repl.run();
        } catch (IOException e) {
            io.exception(e);
        }

    }

    /**
     * Runs the interactive shell on the plain console, without line editing.
     * @param env the environment
     * @param verbose true to show diagnostics
     * @param seedScope a scope with variables to start with, or null
     * @param suppressBanner true to skip the welcome banner
     */
    protected static void runPlainConsole(final JanitorEnvironment env, final boolean verbose, final @Nullable VariableScope seedScope, final boolean suppressBanner) {
        final JanitorRuntime runtime = createStdoutRuntime(env);
        final ConsoleReplIO io = new ConsoleReplIO() {
            @Override
            public void verbose(final String text) {
                if (verbose) {
                    System.out.println("| " + text);
                }
            }
        };
        JanitorRepl repl = new JanitorRepl(runtime, io);
        seedRepl(repl, seedScope, suppressBanner);
        try {
            repl.run();
        } catch (IOException e) {
            io.exception(e);
        }
    }

    /**
     * For -i: merges a just-run script's top-level scope into the freshly created REPL's global scope
     * (seedScope is null if the script failed before producing one -- see runScriptFile()).
     * <p>
     * suppressBanner skips the REPL's welcome banner -- either because the user already saw a script
     * run (-i), or because they explicitly asked for quiet (-q).
     */
    static void seedRepl(final JanitorRepl repl, final @Nullable VariableScope seedScope, final boolean suppressBanner) {
        if (seedScope != null) {
            repl.getGlobalScope().replEatScope(seedScope);
        }
        if (suppressBanner) {
            repl.setLogo(null);
        }
    }

}
