// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.features;

import com.eischet.janitor.JanitorTest;
import com.eischet.janitor.api.errors.glue.JanitorControlFlowException;
import com.eischet.janitor.api.errors.runtime.JanitorRuntimeException;
import com.eischet.janitor.logging.JanitorLogger;
import com.eischet.janitor.api.metadata.ScriptType;
import com.eischet.janitor.api.scopes.ScriptBindings;
import com.eischet.janitor.api.errors.runtime.JanitorCancelledException;
import com.eischet.janitor.api.errors.runtime.JanitorTimeLimitExceededException;
import com.eischet.janitor.env.JanitorDefaultEnvironment;
import com.eischet.janitor.repl.JanitorRepl;
import com.eischet.janitor.repl.PartialParseResult;
import com.eischet.janitor.repl.ReplIO;
import com.eischet.janitor.runtime.OutputCatchingTestRuntime;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

public class ReplTestCase extends JanitorTest {


    static class FakeLoggingIO implements ReplIO {
        protected static final JanitorLogger log = JanitorLogger.getLogger(ReplTestCase.class);

        @Override
        public String readLine(final String prompt) throws IOException {
            return null;
        }

        @Override
        public void print(String message) {
            log.info("{}", message);
        }

        @Override
        public void println(final String text) {
            log.info("{}", text);
        }

        @Override
        public void error(final String text) {
            log.error("{}", text);
        }

        @Override
        public void exception(final Exception e) {
            log.error("exception", e);
        }
    }


    @Test
    public void partialParsing() throws JanitorControlFlowException, JanitorRuntimeException {
        final OutputCatchingTestRuntime rt = OutputCatchingTestRuntime.fresh();
        final JanitorRepl repl = new JanitorRepl(rt, new FakeLoggingIO());
        assertEquals(PartialParseResult.OK, repl.parse("x = 17;"));


        assertEquals(PartialParseResult.INCOMPLETE, repl.parse("if (x < 20) {"));
        assertEquals(PartialParseResult.INCOMPLETE, repl.parse("if (x < 20) {\n  print(x);"));
        assertEquals(PartialParseResult.OK, repl.parse("if (x < 20) {\n  print(x);\n}"));


        repl.parse("if (x > 5) { return 'X is greater than five'; }");


        rt.resetOutput();
        repl.parse("print('x has value:', x);");
        log.info("output: {}", rt.getAllOutput());

        assertEquals("x has value: 17\n", rt.getAllOutput());

        rt.resetOutput();
        repl.parse("function double(x) { return 2*x; }");
        repl.parse("print('double(17) =', double(17));");
        assertEquals("double(17) = 34\n", rt.getAllOutput());


    }

    @Test
    public void dirListsTheVariablesOfTheSession() throws JanitorControlFlowException, JanitorRuntimeException {
        final OutputCatchingTestRuntime rt = OutputCatchingTestRuntime.fresh();
        final JanitorRepl repl = new JanitorRepl(rt, new FakeLoggingIO());
        repl.parse("x = 17;");
        repl.parse("function twice(n) { return 2 * n; }");
        rt.resetOutput();
        repl.parse("print(dir());");
        assertEquals("[twice, x]\n", rt.getAllOutput());
    }

    // Regression tests for the "()/{}/[] inside a string or comment permanently sticks the REPL
    // in '...' continuation mode" bug: the incomplete-input heuristics used to count brackets
    // and triple-quote delimiters over the raw characters, without knowing whether they were
    // inside a string literal or a comment.

    @Test
    public void bracketInsideAStringDoesNotTriggerContinuation() throws JanitorControlFlowException, JanitorRuntimeException {
        final OutputCatchingTestRuntime rt = OutputCatchingTestRuntime.fresh();
        final JanitorRepl repl = new JanitorRepl(rt, new FakeLoggingIO());
        assertEquals(PartialParseResult.OK, repl.parse("print(\"(\");"));
        assertEquals(PartialParseResult.OK, repl.parse("x = \"{[(\";"));
    }

    @Test
    public void bracketInsideALineCommentDoesNotTriggerContinuation() throws JanitorControlFlowException, JanitorRuntimeException {
        final OutputCatchingTestRuntime rt = OutputCatchingTestRuntime.fresh();
        final JanitorRepl repl = new JanitorRepl(rt, new FakeLoggingIO());
        assertEquals(PartialParseResult.OK, repl.parse("x = 1; // ("));
    }

    @Test
    public void bracketInsideABlockCommentDoesNotTriggerContinuation() throws JanitorControlFlowException, JanitorRuntimeException {
        final OutputCatchingTestRuntime rt = OutputCatchingTestRuntime.fresh();
        final JanitorRepl repl = new JanitorRepl(rt, new FakeLoggingIO());
        assertEquals(PartialParseResult.OK, repl.parse("x = 1; /* ( { [ */"));
    }

    @Test
    public void tripleQuoteInsideAStringOrCommentDoesNotTriggerContinuation() throws JanitorControlFlowException, JanitorRuntimeException {
        final OutputCatchingTestRuntime rt = OutputCatchingTestRuntime.fresh();
        final JanitorRepl repl = new JanitorRepl(rt, new FakeLoggingIO());
        assertEquals(PartialParseResult.OK, repl.parse("x = '\"\"\"'; // \"\"\""));
    }

    @Test
    public void aGenuinelyUnclosedBracketStillTriggersContinuation() throws JanitorControlFlowException, JanitorRuntimeException {
        final OutputCatchingTestRuntime rt = OutputCatchingTestRuntime.fresh();
        final JanitorRepl repl = new JanitorRepl(rt, new FakeLoggingIO());
        assertEquals(PartialParseResult.INCOMPLETE, repl.parse("print("));
        assertEquals(PartialParseResult.OK, repl.parse("print(\n17);"));
    }

    @Test
    public void aGenuinelyUnclosedTripleQuotedStringStillTriggersContinuationUntilClosed() throws JanitorControlFlowException, JanitorRuntimeException {
        final OutputCatchingTestRuntime rt = OutputCatchingTestRuntime.fresh();
        final JanitorRepl repl = new JanitorRepl(rt, new FakeLoggingIO());
        assertEquals(PartialParseResult.INCOMPLETE, repl.parse("x = \"\"\"line one"));
        assertEquals(PartialParseResult.OK, repl.parse("x = \"\"\"line one\nline two\"\"\";"));
    }

    @Test
    public void resetBufferRecoversFromAStuckContinuationWithoutLosingGlobals() throws JanitorControlFlowException, JanitorRuntimeException {
        final OutputCatchingTestRuntime rt = OutputCatchingTestRuntime.fresh();
        final JanitorRepl repl = new JanitorRepl(rt, new FakeLoggingIO());

        repl.acceptText("x = 42;");
        assertEquals(repl.getDefaultPrompt(), repl.getPrompt());

        repl.acceptText("print(");
        assertEquals(repl.getContinuePrompt(), repl.getPrompt(), "an unclosed '(' should put the REPL into continuation mode");

        repl.resetBuffer();
        assertEquals(repl.getDefaultPrompt(), repl.getPrompt());

        rt.resetOutput();
        repl.parse("print(x);");
        assertEquals("42\n", rt.getAllOutput(), "the global defined before getting stuck must still be there after resetBuffer()");
    }


    @Test
    public void declarationsNameWhatTheHostBoundAndWhatTheSessionDefined() throws JanitorControlFlowException, JanitorRuntimeException {
        final OutputCatchingTestRuntime rt = OutputCatchingTestRuntime.fresh();
        final JanitorRepl repl = new JanitorRepl(rt, new FakeLoggingIO());
        repl.getGlobalScope().bind("host", rt.getEnvironment().getBuiltinTypes().map());
        repl.parse("/** the answer */ answer = 42;");
        repl.parse("name = 'x';");
        repl.parse("items = [1, 2];");
        repl.parse("when = @2024-01-01;");
        for (int i = 0; i < 200; i++) {
            repl.parse("v" + i + " = " + i + ";");
        }

        final Map<String, ScriptBindings.Declaration> declared = repl.declarations().stream()
                .collect(Collectors.toMap(ScriptBindings.Declaration::getName, Function.identity()));
        assertEquals(205, declared.size());
        assertEquals(ScriptType.MAP, declared.get("host").getType());
        assertEquals(ScriptType.INT, declared.get("answer").getType());
        assertEquals("the answer", declared.get("answer").getHelp());
        assertEquals(ScriptType.STRING, declared.get("name").getType());
        assertInstanceOf(ScriptType.ListOf.class, declared.get("items").getType());
        assertEquals(ScriptType.DATE, declared.get("when").getType());
        assertEquals(ScriptType.INT, declared.get("v199").getType());
    }

    @Test
    public void declarationsFollowTheCurrentValue() throws JanitorControlFlowException, JanitorRuntimeException {
        final OutputCatchingTestRuntime rt = OutputCatchingTestRuntime.fresh();
        final JanitorRepl repl = new JanitorRepl(rt, new FakeLoggingIO());
        repl.parse("x = 1;");
        repl.parse("x = 'now a string';");
        assertEquals(ScriptType.STRING, repl.declarations().stream().filter(d -> d.getName().equals("x")).findFirst().orElseThrow().getType());
    }


    @Test
    public void anInputWithASyntaxErrorDoesNotRunAtAll() throws JanitorControlFlowException, JanitorRuntimeException {
        final OutputCatchingTestRuntime rt = OutputCatchingTestRuntime.fresh();
        final StringBuilder shown = new StringBuilder();
        final JanitorRepl repl = new JanitorRepl(rt, new FakeLoggingIO() {
            @Override
            public void println(final String text) {
                shown.append(text).append("\n");
            }

            @Override
            public void error(final String text) {
                shown.append("error: ").append(text).append("\n");
            }
        });
        repl.parse("x = 1;");
        rt.resetOutput();
        assertEquals(PartialParseResult.OK, repl.parse("print('ran'); x = 2; 1 +* 2;"));
        assertEquals("", rt.getAllOutput(), "nothing of an input with a syntax error runs");
        assertEquals(PartialParseResult.OK, repl.parse("1 +* 2;"));
        assertEquals(2, shown.toString().lines().filter(line -> line.startsWith("error: Syntax Error")).count(), shown::toString);
        assertEquals(0, shown.toString().lines().filter(line -> !line.startsWith("error: ")).count(), shown::toString);
        repl.parse("print(x);");
        assertEquals("1\n", rt.getAllOutput());
    }


    @Test
    public void anEndlessInputEndsAtTheRunTimeLimitOfTheSetup() {
        final OutputCatchingTestRuntime rt = OutputCatchingTestRuntime.fresh();
        final JanitorRepl repl = new JanitorRepl(rt, new FakeLoggingIO());
        repl.setProcessSetup(process -> process.setMaxRunTime(Duration.ofMillis(300)));
        assertTimeoutPreemptively(Duration.ofSeconds(10), () ->
                assertThrows(JanitorTimeLimitExceededException.class, () -> repl.parse("n = 0; while (true) { n = n + 1; }")));
    }

    @Test
    public void anEndlessInputEndsAtTheRunTimeLimitOfTheEnvironment() {
        final OutputCatchingTestRuntime rt = OutputCatchingTestRuntime.fresh(env -> ((JanitorDefaultEnvironment) env).setMaxRunTime(Duration.ofMillis(300)));
        final JanitorRepl repl = new JanitorRepl(rt, new FakeLoggingIO());
        assertTimeoutPreemptively(Duration.ofSeconds(10), () ->
                assertThrows(JanitorTimeLimitExceededException.class, () -> repl.parse("while (true) { }")));
    }

    @Test
    public void anotherThreadCanCancelARunningInput() throws JanitorControlFlowException, JanitorRuntimeException {
        final OutputCatchingTestRuntime rt = OutputCatchingTestRuntime.fresh();
        final JanitorRepl repl = new JanitorRepl(rt, new FakeLoggingIO());
        final AtomicBoolean token = new AtomicBoolean();
        repl.setProcessSetup(process -> process.setCancellation(token));
        final Thread canceller = new Thread(() -> {
            try {
                Thread.sleep(300);
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            }
            token.set(true);
        });
        canceller.start();
        assertTimeoutPreemptively(Duration.ofSeconds(10), () ->
                assertThrows(JanitorCancelledException.class, () -> repl.parse("while (true) { }")));
        // the session goes on with a fresh token
        token.set(false);
        repl.parse("x = 3;");
        rt.resetOutput();
        repl.parse("print(x);");
        assertEquals("3\n", rt.getAllOutput());
    }


    @Test
    public void underscoreHoldsTheLastShownResult() throws JanitorControlFlowException, JanitorRuntimeException {
        final OutputCatchingTestRuntime rt = OutputCatchingTestRuntime.fresh();
        final JanitorRepl repl = new JanitorRepl(rt, new FakeLoggingIO());
        repl.parse("20 + 1;");
        repl.parse("_ * 2;");
        repl.parse("x = 'an assignment shows nothing';");
        repl.parse("print('neither does a call that returns null');");
        repl.parse("if (true) { y = 3; }");
        rt.resetOutput();
        repl.parse("print(_);");
        assertEquals("42\n", rt.getAllOutput());
    }

    @Test
    public void underscoreFollowsShownResultsThroughALongSession() throws JanitorControlFlowException, JanitorRuntimeException {
        final OutputCatchingTestRuntime rt = OutputCatchingTestRuntime.fresh();
        final JanitorRepl repl = new JanitorRepl(rt, new FakeLoggingIO());
        repl.parse("0;");
        for (int i = 0; i < 1000; i++) {
            repl.parse("_ + 1;");
        }
        rt.resetOutput();
        repl.parse("print(_);");
        assertEquals("1000\n", rt.getAllOutput());
    }

    @Test
    public void anUnderscoreOfTheUserIsNeverOverwritten() throws JanitorControlFlowException, JanitorRuntimeException {
        final OutputCatchingTestRuntime rt = OutputCatchingTestRuntime.fresh();
        final JanitorRepl repl = new JanitorRepl(rt, new FakeLoggingIO());
        repl.parse("1;");
        repl.parse("_ = 'mine';");
        repl.parse("2;");
        rt.resetOutput();
        repl.parse("print(_);");
        assertEquals("mine\n", rt.getAllOutput());
        assertEquals(1, repl.declarations().stream().filter(d -> d.getName().equals("_")).count(), "the user's own _ is a variable of the session");
    }

    @Test
    public void theAutomaticUnderscoreIsNoVariableOfTheSession() throws JanitorControlFlowException, JanitorRuntimeException {
        final OutputCatchingTestRuntime rt = OutputCatchingTestRuntime.fresh();
        final JanitorRepl repl = new JanitorRepl(rt, new FakeLoggingIO());
        repl.parse("1;");
        assertEquals(0, repl.declarations().stream().filter(d -> d.getName().equals("_")).count());
    }

}
