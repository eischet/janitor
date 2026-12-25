// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.runtime;

import com.eischet.janitor.api.Janitor;
import com.eischet.janitor.api.JanitorEnvironment;
import com.eischet.janitor.api.JanitorRuntime;
import com.eischet.janitor.api.JanitorScriptProcess;
import com.eischet.janitor.api.RunnableScript;
import com.eischet.janitor.api.errors.compiler.JanitorCompilerException;
import com.eischet.janitor.api.errors.compiler.ScriptDiagnostic;
import com.eischet.janitor.api.errors.runtime.JanitorRuntimeException;
import com.eischet.janitor.api.scopes.Location;
import com.eischet.janitor.api.scopes.ResultAndScope;
import com.eischet.janitor.api.scopes.Scope;
import com.eischet.janitor.api.scopes.VariableScope;
import com.eischet.janitor.api.scopes.ScriptSource;
import com.eischet.janitor.api.types.builtin.JNull;
import com.eischet.janitor.api.types.JanitorObject;
import com.eischet.janitor.compiler.CompilerError;
import com.eischet.janitor.compiler.JanitorCompiler;
import com.eischet.janitor.compiler.ast.statement.Script;
import com.eischet.janitor.lang.JanitorLexer;
import com.eischet.janitor.lang.JanitorParser;
import com.eischet.janitor.logging.JanitorLogger;
import com.eischet.janitor.toolbox.json.api.JsonException;
import com.eischet.janitor.toolbox.json.api.JsonExportableObject;
import com.eischet.janitor.toolbox.json.api.JsonOutputStream;
import org.antlr.v4.runtime.*;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.Unmodifiable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** A compiled script, which can be run. */
public class JanitorScript implements RunnableScript, JsonExportableObject {

    private static final JanitorLogger log = JanitorLogger.getLogger(JanitorScript.class);

    private final @NotNull JanitorEnvironment environment;
    private final @NotNull ScriptSource module;
    private final @Nullable Script scriptObject;
    private final @NotNull List<String> issues;
    private final @NotNull List<ScriptDiagnostic> diagnostics = new ArrayList<>();
    private @Nullable Exception compilerException;


    /**
     * Compiles a script.
     * @param environment the environment the script runs in
     * @param moduleName  the name of the script, for messages
     * @param source      the source code
     * @throws JanitorCompilerException if the script does not compile
     */
    public JanitorScript(final @NotNull JanitorEnvironment environment,
                         final @NotNull String moduleName,
                         final @NotNull String source) throws JanitorCompilerException {
        this(environment, moduleName, source, null, false, false);
    }

    /**
     * Compiles a script that knows where it came from.
     * @param environment the environment the script runs in
     * @param moduleName  the name of the script, for messages
     * @param source      the source code
     * @param origin      where the source came from, e.g. the absolute path of a file, or null; see {@link ScriptSource#getOrigin()}
     * @throws JanitorCompilerException if the script does not compile
     */
    public JanitorScript(final @NotNull JanitorEnvironment environment,
                         final @NotNull String moduleName,
                         final @NotNull String source,
                         final @Nullable String origin) throws JanitorCompilerException {
        this(environment, moduleName, source, origin, false, false);
    }

    /**
     * Compiles a script.
     * @param environment the environment the script runs in
     * @param moduleName  the name of the script, for messages
     * @param source      the source code
     * @param checking    only check: keep the problems instead of throwing them
     * @param verbose     log details of the compilation
     * @throws JanitorCompilerException if the script does not compile and this is not a check
     */
    public JanitorScript(final @NotNull JanitorEnvironment environment,
                         final @NotNull String moduleName,
                         final @NotNull String source,
                         final boolean checking,
                         final boolean verbose) throws JanitorCompilerException {
        this(environment, moduleName, source, null, checking, verbose);
    }

    /**
     * Compiles a script.
     * @param environment the environment the script runs in
     * @param moduleName  the name of the script, for messages
     * @param source      the source code
     * @param origin      where the source came from, or null; see {@link ScriptSource#getOrigin()}
     * @param checking    only check: keep the problems instead of throwing them
     * @param verbose     log details of the compilation
     * @throws JanitorCompilerException if the script does not compile and this is not a check
     */
    public JanitorScript(final @NotNull JanitorEnvironment environment,
                         final @NotNull String moduleName,
                         final @NotNull String source,
                         final @Nullable String origin,
                         final boolean checking,
                         final boolean verbose) throws JanitorCompilerException {
        InterpreterClasses.load();
        this.environment = environment;
        this.module = new ScriptSource(moduleName, source, origin);

        final JanitorANTLRErrorListener recorder = new JanitorANTLRErrorListener(source);

        JanitorParser.ScriptContext script = null;
        try {
            script = parseScript(source, recorder);
        } catch (CompilerError e) {
            throw new JanitorCompilerException(e);
        } catch (JanitorCompilerException e) {
            if (!checking || !isTooDeeplyNested(e)) {
                throw e;
            }
            this.compilerException = e;
            diagnostics.add(ScriptDiagnostic.error(e.getMessage()));
        }
        issues = recorder.getIssues();
        diagnostics.addAll(recorder.getDiagnostics());



        if (!issues.isEmpty()) {
            final String errorMessage = String.format("found %s issues compiling %s: \n  %s", issues.size(), moduleName, String.join("\n  ", issues));
            // log.error("found {} issues compiling {}: \n  {}", issues.size(), moduleName, errorMessage);
            if (checking) {
                this.compilerException = new JanitorCompilerException(errorMessage);
            } else {
                throw new JanitorCompilerException(errorMessage);
            }
        }

        if (!checking) {
            try {
                scriptObject = JanitorCompiler.build(environment, module, script, source, verbose);
            } catch (StackOverflowError e) {
                throw tooDeeplyNested(e);
            }
        } else if (issues.isEmpty() && script != null) {
            // after syntax errors, the compiler only trips over what the parser made of them (and logs warnings about it),
            // so a check stops at the syntax errors; editors check on every key stroke
            Script myScript = null;
            try {
                myScript = JanitorCompiler.build(environment, module, script, source, verbose);
            } catch (RuntimeException compilerException) {
                this.compilerException = compilerException;
                log.debug("compiler check error in script {}", moduleName, compilerException);
                if (diagnostics.isEmpty()) {
                    diagnostics.add(diagnosticOf(compilerException));
                }
            } catch (StackOverflowError e) {
                this.compilerException = tooDeeplyNested(e);
                diagnostics.add(ScriptDiagnostic.error(compilerException.getMessage()));
            }
            scriptObject = myScript;
        } else {
            scriptObject = null;
        }
    }

    // LATER: it would be preferable to throw the exception during the check, because it is an error nevertheless
    @Override
    public @Nullable Exception getCompilerException() {
        return compilerException;
    }

    /**
     * @param obj the value, may be null
     * @return the string representation of the value, or null if the value is null or the Janitor null value
     */
    public static @Nullable String hostString(final JanitorObject obj) {
        return obj == null || obj == JNull.NULL ? null : obj.janitorToString();
    }

    private static ScriptDiagnostic diagnosticOf(final RuntimeException e) {
        if (e instanceof CompilerError error && error.getLocation() != null) {
            final Location at = error.getLocation();
            // the location ends at the start of the last token, so the marker covers at least one character
            final int endColumn = at.getEndLine() == at.getLine() ? Math.max(at.getEndColumn(), at.getColumn()) + 1 : at.getEndColumn() + 1;
            return ScriptDiagnostic.error(at.getLine(), at.getColumn(), at.getEndLine(), endColumn, error.getDetail());
        }
        return ScriptDiagnostic.error(e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage());
    }

    @Override
    public @NotNull @Unmodifiable List<ScriptDiagnostic> getDiagnostics() {
        return List.copyOf(diagnostics);
    }

    @Override
    public @NotNull @Unmodifiable List<Integer> getStatementLines() {
        return module.getStatementLocations().stream().map(Location::getLine).toList();
    }

    @Override
    public @Nullable String getDocumentation() {
        return scriptObject == null ? null : scriptObject.getDocumentation();
    }

    @Override
    public @NotNull @Unmodifiable List<String> getIssues() {
        return List.copyOf(issues);
    }

    /**
     * Parses a script, and logs any compiler warnings.
     * @param text the source code
     * @return the parse tree
     * @throws JanitorCompilerException if the script cannot be parsed
     */
    public static JanitorParser.ScriptContext parseScript(final @NotNull String text) throws JanitorCompilerException {
        final JanitorANTLRErrorListener listener = new JanitorANTLRErrorListener(text);
        try {
            return parseScript(text, listener);
        } finally {
            if (listener.hasIssues()) {
                final String caption = listener.numberOfIssues() == 1 ? "compiler warning" : "compiler warnings";
                log.warn("{} {}:\n  {}", listener.numberOfIssues(), caption, String.join("\n  ", listener.getIssues()));
            }
        }
    }

    /**
     * Parses a script, reporting problems to the given listener.
     * @param text the source code
     * @param listener receives syntax errors
     * @return the parse tree
     * @throws JanitorCompilerException if the script cannot be parsed
     */
    public static JanitorParser.ScriptContext parseScript(final @NotNull String text, final ANTLRErrorListener listener) throws JanitorCompilerException {
        String modText = text;
        if (text == null || text.isBlank()) {
            modText = "";
        }
        try {
            final CharStream stream = CharStreams.fromString(modText);
            final JanitorLexer lexer = new JanitorLexer(stream);
            if (listener != null) {
                lexer.removeErrorListener(ConsoleErrorListener.INSTANCE);
                lexer.addErrorListener(listener);
            }
            final CommonTokenStream tokenStream = new CommonTokenStream(lexer);
            final JanitorParser parser = new JanitorParser(tokenStream);
            if (listener != null) {
                parser.addErrorListener(listener);
                parser.removeErrorListener(ConsoleErrorListener.INSTANCE);
            }
            parser.setBuildParseTree(true);
            return parser.script();
        } catch (RuntimeException e) {
            throw new JanitorCompilerException(e);
        } catch (StackOverflowError e) {
            throw tooDeeplyNested(e);
        }
    }

    // Overflows again if there is little room left: then it is not the source that is nested too deeply, but the calls that led here.
    static @NotNull JanitorCompilerException tooDeeplyNested(final @NotNull StackOverflowError cause) {
        AbstractScriptProcess.requireStack();
        return new JanitorCompilerException("the source code is nested too deeply", cause);
    }

    private static boolean isTooDeeplyNested(final @NotNull JanitorCompilerException e) {
        return e.getCause() instanceof StackOverflowError;
    }


    @Override
    public @NotNull JanitorObject run(final @NotNull JanitorRuntime runtime, final @NotNull Consumer<JanitorScriptProcess> setup) throws JanitorRuntimeException {
        // The process is constructed with wrapScope=false (the 4-arg constructor), so its main scope IS this global scope
        // instance, not a fresh child of it; the setup callback binds there. process.run() already calls
        // getMainScope().janitorLeaveScope() in its own finally block -- calling globalScope.janitorLeaveScope() again here
        // used to double-fire janitorLeaveScope() on every object bound in this scope (one janitorEnterScope() call per
        // binding, but two janitorLeaveScope() calls), which is exactly why ref-counted cleanup objects like
        // JanitorHttpClient logged a "RefCounter was already zeroed" warning on essentially every run.
        final VariableScope globalScope = VariableScope.createGlobalScope(runtime.getEnvironment(), module);
        final RunningScriptProcess process = new RunningScriptProcess(runtime, globalScope, module.getName(), scriptObject);
        setup.accept(process);
        return process.run();
    }

    @Override
    public @NotNull JanitorObject runInScope(final @NotNull JanitorRuntime runtime, final @NotNull Consumer<JanitorScriptProcess> setup, final Scope parentScope) throws JanitorRuntimeException {
        final VariableScope globalScope = VariableScope.createMainScope(runtime.getEnvironment(), parentScope);
        final RunningScriptProcess process = new RunningScriptProcess(runtime, globalScope, module.getName(), scriptObject);
        setup.accept(process);
        return process.run();
    }


    @Override
    public @NotNull ResultAndScope runAndKeepGlobals(final @NotNull JanitorRuntime runtime, final @NotNull Consumer<JanitorScriptProcess> setup) throws JanitorRuntimeException {
        final VariableScope globalScope = VariableScope.createGlobalScope(runtime.getEnvironment(), module);
        final RunningScriptProcess process = new RunningScriptProcess(runtime, globalScope, module.getName(), scriptObject);
        setup.accept(process);
        return new ResultAndScope(process.getMainScope(), process.run());
    }

    @Override
    public @NotNull ResultAndScope runInScopeAndKeepGlobals(final @NotNull JanitorRuntime runtime, final VariableScope parentScope) throws JanitorRuntimeException {
        final RunningScriptProcess process = new RunningScriptProcess(runtime, parentScope, module.getName(), scriptObject);
        return new ResultAndScope(process.getMainScope(), process.run());
    }


    /**
     * @return the source code of this script
     */
    public String getSource() {
        return scriptObject.getSource();
    }


    @Override
    public boolean isDefaultOrEmpty() {
        return false; // never omit the script in JSON
    }

    @Override
    public void writeJson(JsonOutputStream producer) throws JsonException {
        producer.beginObject();
        producer.optional("script", scriptObject);
        producer.endObject();
    }

}
