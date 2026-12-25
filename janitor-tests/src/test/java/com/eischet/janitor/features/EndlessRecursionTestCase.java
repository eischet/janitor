// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.features;

import com.eischet.janitor.JanitorTest;
import com.eischet.janitor.api.Janitor;
import com.eischet.janitor.api.JanitorScriptProcess;
import com.eischet.janitor.api.errors.runtime.JanitorAbortException;
import com.eischet.janitor.api.types.functions.JCallArgs;
import com.eischet.janitor.api.types.functions.JCallable;
import com.eischet.janitor.lang.JNativeMethod;
import com.eischet.janitor.runtime.DebugSession;
import com.eischet.janitor.runtime.OutputCatchingTestRuntime;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** An endless recursion ends the script with a Janitor error, never with a Java error that hosts do not expect. */
public class EndlessRecursionTestCase extends JanitorTest {

    private static final int[] STACK_SIZES = {256 * 1024, 512 * 1024, 1024 * 1024};

    // different stack sizes, so that the stack runs out at different places in the interpreter
    private static void runWithSmallStacks(final OutputCatchingTestRuntime runtime, final String source) throws Exception {
        runWithSmallStacks(runtime, source, process -> { });
    }

    private static void runWithSmallStacks(final OutputCatchingTestRuntime runtime, final String source, final Consumer<JanitorScriptProcess> setup) throws Exception {
        for (final int size : STACK_SIZES) {
            for (int i = 0; i < 10; i++) {
                final AtomicReference<Throwable> thrown = new AtomicReference<>();
                final Thread thread = new Thread(null, () -> {
                    try {
                        runtime.compile("test", source).run(runtime, setup);
                    } catch (Throwable e) {
                        thrown.set(e);
                    }
                }, "small stack", size + i * 8192L);
                thread.start();
                thread.join();
                final Throwable e = assertInstanceOf(JanitorAbortException.class, thrown.get());
                assertTrue(e.getMessage().contains("too many nested calls"), e.getMessage());
                assertTrue(e.getMessage().length() < 20_000, "length of the message: " + e.getMessage().length());
            }
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "function f() { return f(); } f();",
            "function f() { return f(); } try { f(); } catch (e) { print('caught'); }",
            "function f(n) { if (n > 0) { for (i in [1, 2]) { f(n + 1); } } } try { f(1); } catch (e) { print('caught'); }",
            "function f() { return [1].map(x -> f()); } try { f(); } catch (e) { print('caught'); }",
            "function f() { return '${f()}'.expand({f: f}); } try { f(); } catch (e) { print('caught'); }",
            "f = null; f = () -> f(); try { f(); } catch (e) { print('caught'); }",
            "function f() { try { f(); } catch (e) { print('caught'); } } f();"
    })
    void theHostGetsAJanitorError(final String source) throws Exception {
        final OutputCatchingTestRuntime runtime = OutputCatchingTestRuntime.fresh();
        runWithSmallStacks(runtime, source);
        assertEquals("", runtime.getAllOutput());
    }

    @Test
    void finallySeesItsVariables() throws Exception {
        final OutputCatchingTestRuntime runtime = OutputCatchingTestRuntime.fresh();
        runWithSmallStacks(runtime, """
                function f(n) { if (n > 0) { return f(n + 1); } }
                function g(name) { if (true) { inner = "inner"; try { f(1); } finally { print(name, inner); } } }
                g("outer");
                """);
        assertEquals("outer inner\n".repeat(10 * STACK_SIZES.length), runtime.getAllOutput());
    }

    @Test
    void withADebugger() throws Exception {
        final OutputCatchingTestRuntime runtime = OutputCatchingTestRuntime.fresh();
        runWithSmallStacks(runtime, "function f() { return f(); } try { f(); } catch (e) { print('caught'); }", process -> process.setDebugger(new DebugSession(pause -> { })));
        assertEquals("", runtime.getAllOutput());
    }

    @Test
    void hostsCanCallAFunctionThatNeverEnds() throws Exception {
        final OutputCatchingTestRuntime runtime = OutputCatchingTestRuntime.fresh();
        final AtomicReference<Throwable> thrown = new AtomicReference<>();
        runtime.compile("test", "function f() { return f(); } callback(f);").run(runtime, process -> process.bind("callback",
                new JNativeMethod((running, args) -> {
                    try {
                        ((JCallable) args.get(0)).call(running, JCallArgs.empty("f", running));
                    } catch (Throwable e) {
                        thrown.set(e);
                    }
                    return Janitor.NULL;
                })));
        assertInstanceOf(JanitorAbortException.class, thrown.get());
    }

    @Test
    void deepRecursionsThatEndStillWork() throws Exception {
        final OutputCatchingTestRuntime runtime = OutputCatchingTestRuntime.fresh();
        assertEquals("200", runtime.compile("test", "function f(n) { return n == 0 ? 0 : 1 + f(n - 1); } return f(200);").run(runtime).janitorToString());
    }

}
