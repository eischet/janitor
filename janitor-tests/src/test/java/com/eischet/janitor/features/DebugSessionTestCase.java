// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.features;

import com.eischet.janitor.JanitorTest;
import com.eischet.janitor.api.Janitor;
import com.eischet.janitor.api.JanitorScriptProcess;
import com.eischet.janitor.api.RunnableScript;
import com.eischet.janitor.api.errors.compiler.JanitorCompilerException;
import com.eischet.janitor.api.errors.runtime.JanitorCancelledException;
import com.eischet.janitor.api.errors.runtime.JanitorRuntimeException;
import com.eischet.janitor.api.errors.runtime.JanitorTimeLimitExceededException;
import com.eischet.janitor.api.modules.ScriptModule;
import com.eischet.janitor.api.modules.ScriptModuleLazy;
import com.eischet.janitor.api.types.JanitorObject;
import com.eischet.janitor.api.types.functions.JCallable;
import com.eischet.janitor.runtime.DebugSession;
import com.eischet.janitor.runtime.DebugSession.Breakpoint;
import com.eischet.janitor.runtime.OutputCatchingTestRuntime;
import com.eischet.janitor.runtime.PausedScript;
import com.eischet.janitor.runtime.PausedScript.Reason;
import com.eischet.janitor.runtime.PausedScript.VariableKind;
import org.intellij.lang.annotations.Language;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A host can pause scripts with a {@link DebugSession}, step through them and look into them. */
@Timeout(30)
public class DebugSessionTestCase extends JanitorTest {

    private final BlockingQueue<PausedScript> pauses = new LinkedBlockingQueue<>();
    private final DebugSession session = new DebugSession(pauses::add);
    private final ExecutorService executor = Executors.newCachedThreadPool();
    private OutputCatchingTestRuntime runtime = OutputCatchingTestRuntime.fresh();

    @AfterEach
    void tearDown() {
        session.close();
        executor.shutdownNow();
    }

    private void breakAt(final int... lines) {
        session.setBreakpoints("test", Arrays.stream(lines).mapToObj(Breakpoint::new).toList());
    }

    private Future<JanitorObject> start(final @Language("Janitor") String source) throws Exception {
        return start(source, process -> { });
    }

    private Future<JanitorObject> start(final @Language("Janitor") String source, final Consumer<JanitorScriptProcess> setup) throws Exception {
        final RunnableScript script = runtime.compile("test", source);
        return executor.submit(() -> script.run(runtime, process -> {
            process.setDebugger(session);
            setup.accept(process);
        }));
    }

    private PausedScript pausedAt(final int line) throws Exception {
        final PausedScript paused = pauses.poll(10, TimeUnit.SECONDS);
        assertNotNull(paused, "the script did not pause");
        assertEquals(line, paused.getLocation().getLine());
        return paused;
    }

    private static String result(final Future<JanitorObject> run) throws Exception {
        return run.get(10, TimeUnit.SECONDS).janitorToString();
    }

    private static Throwable failure(final Future<JanitorObject> run) {
        return assertThrows(ExecutionException.class, () -> run.get(10, TimeUnit.SECONDS)).getCause();
    }

    private static String eval(final PausedScript paused, final @Language("Janitor") String expression) throws Exception {
        return paused.evaluate(expression).getResult().janitorToString();
    }

    private static List<String> names(final PausedScript paused) {
        return paused.getStack().stream().map(frame -> frame.getName() + ":" + frame.getLocation().getLine()).toList();
    }

    private static String variable(final PausedScript paused, final int frame, final VariableKind kind, final String name) throws Exception {
        final var ofKind = paused.getVariables(paused.getStack().get(frame)).get(kind);
        return ofKind == null || !ofKind.containsKey(name) ? null : ofKind.get(name).janitorToString();
    }

    // ---- breakpoints

    @Test
    void breakpointInTheMainScript() throws Exception {
        breakAt(2);
        final var run = start("a = 1;\nb = a + 1;\nreturn b;");
        final PausedScript paused = pausedAt(2);
        assertEquals(Reason.BREAKPOINT, paused.getReason());
        assertEquals("1", variable(paused, 0, VariableKind.GLOBAL, "a"));
        assertNull(variable(paused, 0, VariableKind.GLOBAL, "b"), "the statement has not run yet");
        assertEquals(List.of(paused), session.getPausedScripts());
        paused.resume();
        assertEquals("2", result(run));
        assertFalse(paused.isPaused());
        assertEquals(List.of(), session.getPausedScripts());
    }

    @Test
    void breakpointOnALineWithoutStatementMovesDown() throws Exception {
        final String source = "a = 1;\n\n// comment\n{\n  b = 2;\n}\nreturn a;";
        assertEquals(List.of(1, 5, 7), runtime.compile("test", source).getStatementLines());
        breakAt(2);
        final var run = start(source);
        pausedAt(5).resume();
        assertEquals("1", result(run));
    }

    @Test
    void severalStatementsOnALinePauseOnce() throws Exception {
        breakAt(1);
        final var run = start("a = 1; b = [1, 2].map(x -> x * 2); c = 3;\nreturn b;");
        pausedAt(1).resume();
        assertEquals("[2, 4]", result(run));
        assertTrue(pauses.isEmpty());
    }

    @Test
    void breakpointsInFunctionLambdaAndElseIf() throws Exception {
        breakAt(2, 5, 9);
        final var run = start("""
                function f(x) {
                  return x + 1;
                }
                r = [1, 2].map(x -> {
                  return f(x);
                });
                if (r == null) {
                  print("no");
                } else if (r[0] == 2) {
                  r = "ok";
                }
                return r;
                """);
        for (int i = 0; i < 2; i++) {
            pausedAt(5).resume();
            final PausedScript inFunction = pausedAt(2);
            assertEquals(List.of("f:2", "lambda:5", "test:4"), names(inFunction));
            inFunction.resume();
        }
        pausedAt(9).resume();
        assertEquals("ok", result(run));
    }

    @Test
    void breakpointInAnImportedModule() throws Exception {
        runtime = OutputCatchingTestRuntime.fresh(env -> env.addModule(new ScriptModule("tools", "factor = 10;\nfunction times(n) {\n  return n * factor;\n}", null)));
        session.setBreakpoints("tools", List.of(new Breakpoint(3)));
        final var run = start("import tools;\nreturn tools.times(4);");
        final PausedScript paused = pausedAt(3);
        assertEquals(List.of("times:3", "test:2"), names(paused));
        assertEquals("4", variable(paused, 0, VariableKind.LOCAL, "n"));
        assertEquals("10", variable(paused, 0, VariableKind.MODULE, "factor"));
        assertNull(variable(paused, 1, VariableKind.MODULE, "factor"));
        assertEquals("40", eval(paused, "n * factor"));
        paused.resume();
        assertEquals("40", result(run));
    }

    @Test
    void breakpointsByOriginTellFilesOfTheSameNameApart() throws Exception {
        final String source = "a = 1;\nreturn a;";
        session.setBreakpointsByOrigin("/a/util.janitor", List.of(new Breakpoint(2)));
        for (final String origin : Arrays.asList("/b/util.janitor", "/a/util.janitor", null)) {
            final RunnableScript script = runtime.compile("util.janitor", source, origin);
            final Future<JanitorObject> run = executor.submit(() -> script.run(runtime, process -> process.setDebugger(session)));
            if ("/a/util.janitor".equals(origin)) {
                pausedAt(2).resume();
            }
            assertEquals("1", result(run));
            assertTrue(pauses.isEmpty());
        }
    }

    @Test
    void breakpointsByNameAndByOriginAddUp() throws Exception {
        session.setBreakpoints("util.janitor", List.of(new Breakpoint(1)));
        session.setBreakpointsByOrigin("/a/util.janitor", List.of(new Breakpoint(2)));
        final RunnableScript script = runtime.compile("util.janitor", "a = 1;\nb = 2;\nreturn b;", "/a/util.janitor");
        final Future<JanitorObject> run = executor.submit(() -> script.run(runtime, process -> process.setDebugger(session)));
        pausedAt(1).resume();
        final PausedScript paused = pausedAt(2);
        session.setBreakpointsByOrigin("/a/util.janitor", List.of());
        paused.resume();
        assertEquals("2", result(run));
    }

    @Test
    void breakpointInACallbackThatInheritsTheDebugger() throws Exception {
        breakAt(2);
        final var run = start("callLater(() -> {\n  return 7;\n});\nreturn 1;", process ->
                process.bindF("callLater", (p, args) -> p.getRuntime().executeCallback(p.getMainScope(), (JCallable) args.get(0), List.of(), callback -> callback.inheritMetaData(p))));
        final PausedScript paused = pausedAt(2);
        assertEquals("callback", paused.getProcessName());
        paused.resume();
        assertEquals("1", result(run));
    }

    @Test
    void conditions() throws Exception {
        session.setBreakpoints("test", List.of(new Breakpoint(2, "i == 3"), new Breakpoint(4, "nonsense.foo")));
        final var run = start("for (i from 1 to 5) {\n  x = i;\n}\nreturn i2;", process -> process.bind("i2", 9));
        final PausedScript hit = pausedAt(2);
        assertEquals("3", eval(hit, "i"));
        assertNull(hit.getError());
        hit.resume();
        final PausedScript broken = pausedAt(4);
        assertEquals(Reason.BREAKPOINT, broken.getReason());
        assertNotNull(broken.getError(), "a condition that fails must not go unnoticed");
        broken.resume();
        assertEquals("9", result(run));
    }

    @Test
    void breakpointsCanChangeWhileTheScriptRuns() throws Exception {
        breakAt(1);
        final var run = start("a = 1;\nb = 2;\nc = 3;\nreturn c;");
        final PausedScript first = pausedAt(1);
        breakAt(3);
        first.resume();
        final PausedScript second = pausedAt(3);
        session.setBreakpoints("test", List.of());
        second.resume();
        assertEquals("3", result(run));
    }

    // ---- steps

    private static final String RECURSION = """
            function fac(n) {
              if (n <= 1) {
                return 1;
              }
              rest = fac(n - 1);
              return n * rest;
            }
            r = fac(3) + fac(1);
            return r;
            """;

    @Test
    void stepInto() throws Exception {
        breakAt(8);
        final var run = start(RECURSION);
        pausedAt(8).stepInto();
        final PausedScript inFac = pausedAt(2);
        assertEquals(Reason.STEP, inFac.getReason());
        inFac.stepInto();
        pausedAt(5).stepInto();
        final PausedScript deeper = pausedAt(2);
        assertEquals(List.of("fac:2", "fac:5", "test:8"), names(deeper));
        assertEquals("2", variable(deeper, 0, VariableKind.LOCAL, "n"));
        assertEquals("3", variable(deeper, 1, VariableKind.LOCAL, "n"));
        deeper.resume();
        assertEquals("7", result(run));
    }

    @Test
    void stepOverStaysInTheFunctionDuringRecursion() throws Exception {
        breakAt(8);
        final var run = start(RECURSION);
        pausedAt(8).stepInto();
        pausedAt(2).stepOver();
        final PausedScript beforeRecursion = pausedAt(5);
        beforeRecursion.stepOver();
        final PausedScript afterRecursion = pausedAt(6);
        assertEquals("3", eval(afterRecursion, "n"));
        // the function returns; the same statement also calls fac(1), which must not be entered
        afterRecursion.stepOver();
        pausedAt(9).stepOver();
        assertEquals("7", result(run));
        assertTrue(pauses.isEmpty());
    }

    @Test
    void stepOut() throws Exception {
        breakAt(3);
        final var run = start(RECURSION);
        final PausedScript innermost = pausedAt(3);
        assertEquals(4, innermost.getStack().size());
        breakAt();
        innermost.stepOut();
        final PausedScript caller = pausedAt(6);
        assertEquals("2", eval(caller, "n"));
        caller.stepOut();
        assertEquals("3", eval(pausedAt(6), "n"));
        session.getPausedScripts().getFirst().stepOut();
        pausedAt(9).resume();
        assertEquals("7", result(run));
    }

    @Test
    void stepOverAFunctionThatFails() throws Exception {
        breakAt(5);
        final var run = start("a = 0; function f() {\n  throw 'x';\n}\ntry {\n  f();\n  a = 1;\n} catch (e) {\n  a = 2;\n}\nreturn a;");
        pausedAt(5).stepOver();
        final PausedScript inCatch = pausedAt(8);
        assertEquals(1, inCatch.getStack().size());
        inCatch.stepOver();
        pausedAt(10).resume();
        assertEquals("2", result(run));
    }

    // ---- errors

    @Test
    void pauseOnErrors() throws Exception {
        session.setPauseOnErrors(true);
        final var run = start("a = 0; function f(x) {\n  return x.nope.nope;\n}\ntry {\n  f(1);\n} catch (e) {\n  a = 2;\n}\nreturn a;");
        final PausedScript paused = pausedAt(2);
        assertEquals(Reason.ERROR, paused.getReason());
        assertInstanceOf(JanitorRuntimeException.class, paused.getError());
        assertEquals("1", eval(paused, "x"));
        assertEquals(2, paused.getStack().size());
        paused.resume();
        assertEquals("2", result(run));
        assertTrue(pauses.isEmpty(), "an error is reported once");
    }

    @Test
    void aTemplateShowsTheVariablesAroundItButNotThoseOfTheCaller() throws Exception {
        session.setPauseOnErrors(true);
        final var run = start("function f(p) { return '<%= missing %>'.expand({v: 3}); }\nfunction g() { hidden = 1; return f(2); }\nreturn g();");
        final PausedScript paused = pauses.poll(10, TimeUnit.SECONDS);
        assertNotNull(paused, "the script did not pause");
        assertEquals("3", variable(paused, 0, VariableKind.GLOBAL, "v"), "a value of the template");
        assertEquals("2", variable(paused, 0, VariableKind.GLOBAL, "p"));
        assertNull(variable(paused, 0, VariableKind.GLOBAL, "hidden"));
        session.close();
        failure(run);
    }

    @Test
    void pauseOnErrorsOfHostCode() throws Exception {
        session.setPauseOnErrors(true);
        final var run = start("a = 1;\nboom();", process -> process.bindF("boom", (p, args) -> {
            throw new IllegalStateException("broken");
        }));
        pausedAt(2).resume();
        assertInstanceOf(JanitorRuntimeException.class, failure(run));
        assertTrue(pauses.isEmpty());
    }

    // ---- variables

    @Test
    void variablesOfNestedScopesAndClosures() throws Exception {
        breakAt(6);
        final var run = start("""
                x = "global";
                function outer(x) {
                  secret = "s";
                  return () -> {
                    if (true) {
                      y = 5;
                    }
                    return secret;
                  };
                }
                inner = outer("argument");
                function call(f, x) {
                  return f();
                }
                return call(inner, "other");
                """);
        final PausedScript paused = pausedAt(6);
        assertEquals("s", variable(paused, 0, VariableKind.CLOSURE, "secret"));
        assertEquals("argument", variable(paused, 0, VariableKind.CLOSURE, "x"));
        assertEquals("global", variable(paused, 0, VariableKind.GLOBAL, "x"));
        assertNull(variable(paused, 0, VariableKind.LOCAL, "x"));
        assertNull(variable(paused, 0, VariableKind.GLOBAL, "print"), "built-in functions are left out");
        assertEquals("other", variable(paused, 1, VariableKind.LOCAL, "x"));
        paused.resume();
        assertEquals("s", result(run));
    }

    @Test
    void contentsAndText() throws Exception {
        breakAt(2);
        final var run = start("a = {list: [1, 'two'], name: 'x'};\nreturn 1;");
        final PausedScript paused = pausedAt(2);
        final JanitorObject a = paused.getVariables(paused.getStack().getFirst()).get(VariableKind.GLOBAL).get("a");
        final var contents = paused.getContents(a);
        assertEquals(List.of("list", "name"), contents.keySet().stream().sorted().toList());
        assertEquals("two", paused.getText(paused.getContents(contents.get("list")).get("1")));
        paused.resume();
        assertEquals("1", result(run));
        assertThrows(IllegalStateException.class, () -> paused.getContents(a));
        assertThrows(IllegalStateException.class, () -> paused.evaluate("1"));
    }

    @Test
    void contentsOfASet() throws Exception {
        breakAt(2);
        final var run = start("a = ['x', 'y', 'x'].toSet();\nreturn 1;");
        final PausedScript paused = pausedAt(2);
        final var contents = paused.getContents(paused.getVariables(paused.getStack().getFirst()).get(VariableKind.GLOBAL).get("a"));
        assertEquals(List.of("0", "1"), List.copyOf(contents.keySet()));
        assertEquals(List.of("x", "y"), contents.values().stream().map(JanitorObject::janitorToString).sorted().toList());
        paused.resume();
        assertEquals("1", result(run));
    }

    // ---- pausing on request

    @Test
    void pauseOnRequestStopsAnEndlessLoop() throws Exception {
        final CountDownLatch looping = new CountDownLatch(1);
        final var run = start("i = 0;\nwhile (i >= 0) {\n  i = (i + 1) % 1000; working();\n}", process ->
                process.bindF("working", (p, args) -> {
                    looping.countDown();
                    return Janitor.NULL;
                }));
        assertTrue(looping.await(10, TimeUnit.SECONDS));
        assertTrue(pauses.isEmpty());
        session.pause();
        final PausedScript paused = pausedAt(3);
        assertEquals(Reason.REQUEST, paused.getReason());
        assertNotNull(variable(paused, 0, VariableKind.GLOBAL, "i"));
        paused.resume();
        assertNull(pauses.poll(200, TimeUnit.MILLISECONDS), "one request pauses a script once");
        session.pause();
        pausedAt(3).terminate();
        assertInstanceOf(JanitorCancelledException.class, failure(run));
    }

    @Test
    void aRequestToPauseDoesNotAffectLaterOrPausedScripts() throws Exception {
        session.pause();
        assertEquals("1", result(start("a = 1;\nreturn a;")));
        breakAt(1);
        final var run = start("a = 1;\nb = 2;\nreturn b;");
        final PausedScript paused = pausedAt(1);
        session.pause();
        paused.resume();
        assertEquals("2", result(run));
        assertTrue(pauses.isEmpty());
    }

    @Test
    void aRequestToPauseRightAfterTheScriptIsContinuedIsNotLost() throws Exception {
        // the listener runs on the script's thread, so the script certainly has not gone on yet when the request comes
        final AtomicReference<DebugSession> impatientSession = new AtomicReference<>();
        final AtomicBoolean first = new AtomicBoolean(true);
        try (DebugSession impatient = new DebugSession(paused -> {
            pauses.add(paused);
            if (first.getAndSet(false)) {
                paused.resume();
                impatientSession.get().pause();
            }
        })) {
            impatientSession.set(impatient);
            impatient.setBreakpoints("test", List.of(new Breakpoint(1)));
            final var run = start("a = 1;\nb = 2;\nc = 3;\nreturn c;", process -> process.setDebugger(impatient));
            assertEquals(Reason.BREAKPOINT, pausedAt(1).getReason());
            final PausedScript paused = pausedAt(2);
            assertEquals(Reason.REQUEST, paused.getReason());
            paused.resume();
            assertEquals("3", result(run));
            assertTrue(pauses.isEmpty(), "one request pauses a script once");
        }
    }

    @Test
    void aRequestToPauseReachesAModuleThatIsBeingImported() throws Exception {
        runtime = OutputCatchingTestRuntime.fresh(env -> env.addModule(new ScriptModule("tools", "a = 1;\nb = 2;", null)));
        // requested while the importing script is in the import statement: the module's code is what runs next
        final var run = start("load();\nreturn 5;", process -> process.bindF("load", (p, args) -> {
            session.pause();
            p.getEnvironment().getModuleByQualifier(p, "tools");
            return Janitor.NULL;
        }));
        final PausedScript paused = pausedAt(1);
        assertEquals("tools", paused.getProcessName());
        assertEquals(Reason.REQUEST, paused.getReason());
        paused.resume();
        assertEquals("5", result(run));
        assertTrue(pauses.isEmpty(), "one request pauses a script once");
    }

    // ---- templates

    @Test
    void anErrorInATemplateIsReportedOnce() throws Exception {
        session.setPauseOnErrors(true);
        final var run = start("a = 1;\nreturn '<%= missing %>'.expand({});");
        final PausedScript paused = pauses.poll(10, TimeUnit.SECONDS);
        assertNotNull(paused, "the script did not pause");
        paused.resume();
        failure(run);
        assertTrue(pauses.isEmpty(), "an error is reported once");
    }

    // ---- the top level of modules

    private static final String MODULE = "factor = 10;\nfactor = factor + 1;\nfunction times(n) {\n  return n * factor;\n}\nstart = times(1);";

    private void withModule(final @Language("Janitor") String source) {
        runtime = OutputCatchingTestRuntime.fresh(env -> env.addModule(new ScriptModule("tools", source, null)));
    }

    @Test
    void breakpointAtTheTopLevelOfAnImportedModule() throws Exception {
        withModule(MODULE);
        session.setBreakpoints("tools", List.of(new Breakpoint(2)));
        final var run = start("import tools;\nreturn tools.factor;");
        final PausedScript paused = pausedAt(2);
        assertEquals("tools", paused.getProcessName());
        assertEquals("10", variable(paused, 0, VariableKind.GLOBAL, "factor"));
        paused.resume();
        assertEquals("11", result(run));
        assertTrue(pauses.isEmpty());
    }

    @Test
    void breakpointAtTheTopLevelOfAModuleThatAModuleImports() throws Exception {
        runtime = OutputCatchingTestRuntime.fresh(env -> {
            env.addModule(new ScriptModule("inner", "a = 1;\nb = 2;", null));
            env.addModule(new ScriptModuleLazy("outer", "import inner;\nc = inner.b;", null));
        });
        session.setBreakpoints("inner", List.of(new Breakpoint(2)));
        final var run = start("import outer;\nreturn outer.c;");
        pausedAt(2).resume();
        assertEquals("2", result(run));
    }

    @Test
    void steppingEntersAModuleAndReturnsToTheImportingScript() throws Exception {
        withModule(MODULE);
        breakAt(1);
        final var run = start("import tools;\na = tools.factor;\nreturn a;");
        pausedAt(1).stepInto();
        final PausedScript first = pausedAt(1);
        assertEquals("tools", first.getProcessName());
        first.stepOver();
        pausedAt(2).stepOver();
        pausedAt(3).stepOver(); // the declaration of the function
        pausedAt(6).stepOver();
        final PausedScript back = pausedAt(2);
        assertEquals("test", back.getProcessName());
        back.stepOver();
        pausedAt(3).resume();
        assertEquals("11", result(run));
    }

    @Test
    void stepOutOfAModuleReturnsToTheImportingScript() throws Exception {
        withModule(MODULE);
        session.setBreakpoints("tools", List.of(new Breakpoint(1)));
        final var run = start("import tools;\na = tools.factor;\nreturn a;");
        pausedAt(1).stepOut();
        final PausedScript back = pausedAt(2);
        assertEquals("test", back.getProcessName());
        back.resume();
        assertEquals("11", result(run));
    }

    @Test
    void stepOverAnImportDoesNotEnterTheModule() throws Exception {
        withModule(MODULE);
        breakAt(1);
        final var run = start("import tools;\nreturn tools.factor;");
        pausedAt(1).stepOver();
        final PausedScript next = pausedAt(2);
        assertEquals("test", next.getProcessName());
        next.resume();
        assertEquals("11", result(run));
    }

    @Test
    void resumingInAModuleEndsTheStepOfTheImportingScript() throws Exception {
        withModule(MODULE);
        breakAt(1);
        final var run = start("import tools;\na = tools.factor;\nreturn a;");
        pausedAt(1).stepInto();
        pausedAt(1).resume();
        assertEquals("11", result(run));
        assertTrue(pauses.isEmpty());
    }

    @Test
    void anErrorAtTheTopLevelOfAModuleIsReportedOnce() throws Exception {
        withModule("a = 1;\nb = a.nope.nope;");
        session.setPauseOnErrors(true);
        final var run = start("import tools;\nreturn 1;");
        final PausedScript paused = pausedAt(2);
        assertEquals("tools", paused.getProcessName());
        assertEquals("1", eval(paused, "a"));
        paused.resume();
        assertInstanceOf(JanitorRuntimeException.class, failure(run));
        assertTrue(pauses.isEmpty(), "an error is reported once");
    }

    @Test
    void terminatingInAModuleEndsTheImportingScript() throws Exception {
        withModule(MODULE);
        session.setBreakpoints("tools", List.of(new Breakpoint(2)));
        final var run = start("try {\n  x = load();\n} catch (e) {\n}\nreturn 1;", process ->
                process.bindF("load", (p, args) -> p.getEnvironment().getModuleByQualifier(p, "tools").janitorGetAttribute(p, "factor", true)));
        pausedAt(2).terminate();
        assertInstanceOf(JanitorCancelledException.class, failure(run));
    }

    @Test
    void aModuleDoesNotInheritTheMetaDataOfTheImportingScript() throws Exception {
        final AtomicBoolean guarded = new AtomicBoolean();
        runtime = OutputCatchingTestRuntime.fresh(env -> env.addModule(new ScriptModule("tools", MODULE, module -> guarded.set(module.getValueGuard() != null))));
        final var run = start("import tools;\nreturn tools.factor;", process -> process.setValueGuard((p, value) -> value));
        assertEquals("11", result(run));
        assertFalse(guarded.get());
    }

    // ---- evaluation

    @Test
    void evaluationCanCallFunctionsAndRunsOnTheScriptThread() throws Exception {
        final AtomicReference<Thread> scriptThread = new AtomicReference<>();
        final AtomicReference<Thread> evaluationThread = new AtomicReference<>();
        breakAt(2, 6);
        final var run = start("function add(n) {\n  count = count + n;\n  return count;\n}\nmark();\nreturn count;", process -> {
            process.bind("count", 1);
            process.bindF("mark", (p, args) -> {
                scriptThread.set(Thread.currentThread());
                return p.getBuiltins().integer(0);
            });
            process.bindF("probe", (p, args) -> {
                evaluationThread.set(Thread.currentThread());
                return p.getBuiltins().integer(0);
            });
        });
        final PausedScript paused = pausedAt(6);
        assertEquals("6", eval(paused, "add(5)")); // does not stop at the breakpoint in add
        eval(paused, "probe()");
        assertEquals(scriptThread.get(), evaluationThread.get());
        assertEquals(6, paused.getLocation().getLine());
        paused.resume();
        assertEquals("6", result(run), "what the expression changed stays changed");
        assertTrue(pauses.isEmpty());
    }

    @Test
    void errorsInAnEvaluationDoNotAffectTheScript() throws Exception {
        session.setPauseOnErrors(true);
        breakAt(4);
        final var run = start("function endless(n) {\n  return endless(n + 1);\n}\nreturn 'fine';");
        final PausedScript paused = pausedAt(4);
        assertThrows(JanitorRuntimeException.class, () -> eval(paused, "nope.nope"));
        assertThrows(JanitorRuntimeException.class, () -> eval(paused, "endless(1)"));
        assertThrows(JanitorCompilerException.class, () -> paused.evaluate("1 +"));
        assertThrows(JanitorCompilerException.class, () -> paused.evaluate("a = 1"));
        assertThrows(JanitorCompilerException.class, () -> paused.evaluate("1; 2"));
        assertTrue(paused.isPaused());
        paused.resume();
        assertEquals("fine", result(run));
        assertTrue(pauses.isEmpty());
    }

    private static final String WITH_ENDLESS_LOOP = "function endless() {\n  while (true) { x = 1; }\n}\nreturn 'fine';";

    @Test
    void anEndlessEvaluationCanBeCancelled() throws Exception {
        breakAt(4);
        final var run = start(WITH_ENDLESS_LOOP);
        final PausedScript paused = pausedAt(4);
        final PausedScript.Evaluation endless = paused.evaluate("endless()");
        Thread.sleep(50);
        endless.cancel();
        assertThrows(JanitorCancelledException.class, endless::getResult);
        final PausedScript.Evaluation inTemplate = paused.evaluate("'<% while (true) { x = 1; } %>'.expand()");
        Thread.sleep(50);
        inTemplate.cancel();
        assertThrows(JanitorRuntimeException.class, inTemplate::getResult);
        assertEquals("2", eval(paused, "1 + 1"));
        paused.resume();
        assertEquals("fine", result(run));
    }

    @Test
    void continuingCancelsAnEndlessEvaluation() throws Exception {
        breakAt(4);
        final var run = start(WITH_ENDLESS_LOOP);
        final PausedScript paused = pausedAt(4);
        final PausedScript.Evaluation endless = paused.evaluate("endless()");
        paused.resume();
        assertThrows(Exception.class, endless::getResult);
        assertEquals("fine", result(run));
    }

    @Test
    void closingTheSessionCancelsAnEndlessCondition() throws Exception {
        session.setBreakpoints("test", List.of(new Breakpoint(4, "endless()")));
        final var run = start(WITH_ENDLESS_LOOP);
        Thread.sleep(100);
        session.close();
        assertEquals("fine", result(run));
    }

    @Test
    void evaluationsDoNotCountTowardsTheInstructionLimit() throws Exception {
        breakAt(4);
        final var run = start("function work() {\n  for (i from 1 to 10000) { x = i; }\n}\nreturn 'fine';", process -> process.setMaxInstructionCount(100));
        final PausedScript paused = pausedAt(4);
        eval(paused, "work()");
        paused.resume();
        assertEquals("fine", result(run));
    }

    @Test
    void evaluationsInAModuleDoNotCountTowardsTheLimitsOfTheImportingRun() throws Exception {
        runtime = OutputCatchingTestRuntime.fresh(env -> env.addModule(new ScriptModule("test", "function work() {\n  for (i from 1 to 10000) { x = i; }\n  return 'worked'; }\na = 1;",
                module -> module.setDebugger(session))));
        breakAt(4);
        final RunnableScript script = runtime.compile("main", "import test; return 'fine';");
        final Future<JanitorObject> run = executor.submit(() -> script.run(runtime, process -> process.setMaxInstructionCount(100)));
        final PausedScript paused = pausedAt(4);
        assertEquals("worked", eval(paused, "work()"));
        paused.resume();
        assertEquals("fine", result(run));
    }

    @Test
    void evaluationsInATemplateDoNotCountTowardsTheLimitsOfItsCaller() throws Exception {
        breakAt(2);
        final var run = start("f = () -> {\n  return 'x'; };\nreturn '<%= f() %>'.expand();", process -> {
            process.setMaxInstructionCount(200);
            process.setMaxRunTime(Duration.ofMillis(500));
        });
        final PausedScript paused = pausedAt(2);
        Thread.sleep(700); // longer than the script may run
        assertEquals("9999", eval(paused, "'<% s = 0; for (i from 1 to 9999) { s = i; } %><%= s %>'.expand()"));
        paused.resume();
        assertEquals("x", result(run));
    }

    // ---- limits, cancellation, end of the session

    private static final String LOOP_AFTER_PAUSE = "a = 1;\nfor (i from 1 to 5000) { a = i; }\nreturn a;";

    @Test
    void aPauseDoesNotCountTowardsTheRunTime() throws Exception {
        breakAt(2);
        final var run = start(LOOP_AFTER_PAUSE, process -> process.setMaxRunTime(Duration.ofSeconds(1)));
        final PausedScript paused = pausedAt(2);
        Thread.sleep(1300);
        paused.resume();
        assertEquals("5000", result(run));
    }

    @Test
    void aPauseInATemplateDoesNotCountTowardsTheRunTimeOfItsCaller() throws Exception {
        breakAt(1);
        final var run = start("f = () -> {\n  return 'x'; };\nt = '<%= f() %>'.expand();\n" + LOOP_AFTER_PAUSE, process -> process.setMaxRunTime(Duration.ofSeconds(1)));
        final PausedScript first = pausedAt(1);
        breakAt(2);
        first.resume();
        final PausedScript inTemplate = pausedAt(2);
        Thread.sleep(1300);
        inTemplate.resume();
        assertEquals("5000", result(run));
    }

    @Test
    void theRunTimeLimitStillWorksAfterAPause() throws Exception {
        breakAt(2);
        final var run = start("a = 1;\nwhile (true) { a = 2; }", process -> process.setMaxRunTime(Duration.ofMillis(300)));
        pausedAt(2).resume();
        assertInstanceOf(JanitorTimeLimitExceededException.class, failure(run));
    }

    @Test
    void theHostCanCancelAPausedScript() throws Exception {
        final AtomicBoolean cancelled = new AtomicBoolean();
        breakAt(1);
        final var run = start("a = 1;\nreturn a;", process -> process.setCancellation(cancelled));
        final PausedScript paused = pausedAt(1);
        cancelled.set(true);
        assertInstanceOf(JanitorCancelledException.class, failure(run));
        assertFalse(paused.isPaused());
    }

    @Test
    void terminateEndsOnlyThisScript() throws Exception {
        final AtomicBoolean shared = new AtomicBoolean();
        breakAt(2);
        final String source = "a = 0; try {\n  a = 1;\n} catch (e) {\n  a = 2;\n}\nreturn a;";
        final var first = start(source, process -> process.setCancellation(shared));
        final PausedScript firstPaused = pausedAt(2);
        final var second = start(source, process -> process.setCancellation(shared));
        final PausedScript secondPaused = pausedAt(2);
        firstPaused.terminate();
        assertInstanceOf(JanitorCancelledException.class, failure(first));
        assertFalse(shared.get());
        assertTrue(secondPaused.isPaused());
        secondPaused.resume();
        assertEquals("1", result(second));
    }

    @Test
    void closingTheSessionContinuesAllScripts() throws Exception {
        breakAt(1, 2);
        final var first = start("a = 1;\nreturn a;");
        final var second = start("a = 1;\nreturn a;");
        pausedAt(1);
        pausedAt(1);
        session.close();
        assertEquals("1", result(first));
        assertEquals("1", result(second));
        assertTrue(pauses.isEmpty());
    }

    @Test
    void theListenerCanLookAndContinueRightAway() throws Exception {
        final AtomicReference<String> seen = new AtomicReference<>();
        try (DebugSession direct = new DebugSession(paused -> {
            try {
                seen.set(eval(paused, "a + 1"));
            } catch (Exception e) {
                seen.set(e.toString());
            }
            paused.resume();
        })) {
            direct.setBreakpoints("test", List.of(new Breakpoint(2)));
            assertEquals("1", runtime.compile("test", "a = 1;\nreturn a;").run(runtime, p -> p.setDebugger(direct)).janitorToString());
        }
        assertEquals("2", seen.get());
    }

    @Test
    void aListenerThatFailsDoesNotBlockTheScript() throws Exception {
        try (DebugSession broken = new DebugSession(paused -> {
            throw new IllegalStateException("broken listener");
        })) {
            broken.setBreakpoints("test", List.of(new Breakpoint(1)));
            assertEquals("1", runtime.compile("test", "return 1;").run(runtime, p -> p.setDebugger(broken)).janitorToString());
        }
    }

}
