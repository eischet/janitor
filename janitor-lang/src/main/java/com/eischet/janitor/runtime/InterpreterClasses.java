// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.runtime;

import com.eischet.janitor.logging.JanitorLogger;

import java.util.List;

/**
 * Initializes the classes of the interpreter before the first script is compiled or run.
 * <p>
 * Java never tries again to initialize a class after this has failed. If a script ran out of stack right when it was the first to
 * use a class, no script could use that class anymore until the JVM is restarted: comparisons, for example, would fail everywhere.
 * So this needs every class with a static initializer that a script may be the first to use.
 * </p>
 */
class InterpreterClasses {

    private static final JanitorLogger log = JanitorLogger.getLogger(InterpreterClasses.class);

    private static final String JANITOR = "com.eischet.janitor.";
    private static final String ANTLR = "org.antlr.v4.runtime.";

    /** The classes of Janitor with a static initializer. */
    static final List<String> WITH_INITIALIZER = List.of(
            "api.Janitor",
            "api.Janitor$1",
            "api.Janitor$MetaData",
            "api.Janitor$MetaData$TypeHint",
            "api.errors.compiler.ScriptDiagnostic$Severity",
            "api.errors.runtime.JanitorRuntimeException",
            "api.metadata.ScriptType",
            "api.scopes.Location",
            "api.scopes.ScriptSource",
            "api.types.builtin.JBool",
            "api.types.builtin.JDate",
            "api.types.builtin.JDateTime",
            "api.types.builtin.JDuration$JDurationKind",
            "api.types.builtin.JNull",
            "api.types.builtin.Traversal",
            "api.types.builtin.Traversal$Operation",
            "api.types.dispatch.FloatConverter",
            "api.types.dispatch.GenericDispatchTable",
            "api.types.dispatch.IntegerConverter",
            "api.types.dispatch.LongConverter",
            "api.types.dispatch.StringConverter",
            "api.types.functions.ParameterKind",
            "api.types.functions.Signature$1",
            "api.types.functions.tree.ArithmeticOperator",
            "api.types.functions.tree.ComparisonOperator",
            "api.types.functions.tree.LogicOperator",
            "compiler.DocComments",
            "compiler.FormalParameter$Kind",
            "compiler.FormalParameters$1",
            "compiler.JanitorAntlrCompiler",
            "compiler.ast.expression.literal.NullLiteral",
            "compiler.ast.function.ScriptFunction",
            "compiler.ast.statement.controlflow.BreakStatement",
            "compiler.ast.statement.controlflow.ContinueStatement",
            "compiler.ast.statement.controlflow.ReturnStatement",
            "env.DefaultBuiltinTypes",
            "env.FilterScript",
            "env.JDateTimeClass",
            "env.JElement",
            "env.JMatcherWrapper",
            "env.JStringClass",
            "env.JanitorDefaultEnvironment",
            "lang.JanitorLexer",
            "lang.JanitorParser",
            "logging.LoggingContext",
            "runtime.AbstractScriptProcess",
            "runtime.ComparisonResult",
            "runtime.DebugSession",
            "runtime.DebugSession$Mode",
            "runtime.JanitorScript",
            "runtime.JanitorSemantics",
            "runtime.PausedScript$Reason",
            "runtime.PausedScript$VariableKind",
            "runtime.modules.CollectionsModule",
            "template.TemplateParser",
            "template.TemplateParser$BlockType",
            "toolbox.i18n.TranslationService",
            "toolbox.json.JsonValues$1",
            "toolbox.json.api.JsonReadMode",
            "toolbox.json.api.JsonStreamRegistry$Holder",
            "toolbox.json.api.JsonTokenType",
            "toolbox.json.api.JsonType",
            "toolbox.json.api.JsonWriteOptions",
            "toolbox.json.api.JsonWriteOptions$EmptyPolicy",
            "toolbox.json.api.JsonWriteOptions$NonFinitePolicy",
            "toolbox.json.impl.NativeInputStream$1",
            "toolbox.json.impl.NativeOutputStream",
            "toolbox.json.impl.NativeOutputStream$1",
            "toolbox.strings.StringHelpers",
            "toolbox.time.DateTimeUtils");

    /** The errors, which a script may need for the first time when the stack is almost used up. */
    private static final List<String> ERRORS = List.of(
            "JanitorStackOverflowException",
            "JanitorNativeException",
            "JanitorArgumentException",
            "JanitorNameException",
            "JanitorTypeException",
            "JanitorNotImplementedException",
            "JanitorInternalException",
            "JanitorScriptThrownException",
            "JanitorCancelledException",
            "JanitorTimeLimitExceededException",
            "JanitorInstructionLimitExceededException");

    /** What the parser uses. */
    private static final List<String> PARSER = List.of(
            "CodePointBuffer$1",
            "CodePointBuffer$Builder",
            "CodePointBuffer$Type",
            "CodePointBuffer",
            "CodePointCharStream$1",
            "CodePointCharStream$CodePoint8BitCharStream",
            "CodePointCharStream$CodePoint16BitCharStream",
            "CodePointCharStream$CodePoint32BitCharStream",
            "CodePointCharStream",
            "BufferedTokenStream",
            "CommonToken",
            "CommonTokenFactory",
            "ConsoleErrorListener",
            "Parser$TrimToSizeListener",
            "ParserRuleContext",
            "Recognizer",
            "VocabularyImpl",
            "atn.ATNConfigSet$ConfigEqualityComparator",
            "atn.ATNSimulator",
            "atn.ATNState",
            "atn.ArrayPredictionContext",
            "atn.EmptyPredictionContext",
            "atn.LexerATNSimulator",
            "atn.ParserATNSimulator",
            "atn.PredictionContext",
            "atn.PredictionMode$AltAndContextConfigEqualityComparator",
            "atn.PredictionMode",
            "atn.SemanticContext$Empty",
            "atn.SingletonPredictionContext",
            "atn.Transition",
            "misc.Array2DHashSet",
            "misc.IntegerList",
            "misc.Interval",
            "misc.IntervalSet",
            "misc.ObjectEqualityComparator");

    private static volatile boolean loaded = false;

    private InterpreterClasses() {
    }

    /**
     * Initializes the classes, unless this has been done. This is not done in a static initializer, because threads that need the
     * classes in different orders could then wait for each other forever.
     */
    static void load() {
        if (!loaded) {
            load(JANITOR, WITH_INITIALIZER);
            load(JANITOR + "api.errors.runtime.", ERRORS);
            load(ANTLR, PARSER);
            loaded = true;
        }
    }

    private static void load(final String prefix, final List<String> names) {
        for (final String name : names) {
            try {
                Class.forName(prefix + name, true, InterpreterClasses.class.getClassLoader());
            } catch (ClassNotFoundException | LinkageError e) {
                // whoever really needs the class gets the error
                log.warn("cannot load {}{}: {}", prefix, name, e);
            }
        }
    }

}
