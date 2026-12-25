// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.features;

import com.eischet.janitor.JanitorTest;
import com.eischet.janitor.api.errors.runtime.JanitorStackOverflowException;
import com.eischet.janitor.runtime.OutputCatchingTestRuntime;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** An endless recursion that goes on in its finally blocks ends, too, and still leaves other finally blocks alone. */
public class RecursionInFinallyTestCase extends JanitorTest {

    private static Throwable run(final OutputCatchingTestRuntime runtime, final String source) throws Exception {
        final AtomicReference<Throwable> thrown = new AtomicReference<>();
        final Thread thread = new Thread(null, () -> {
            try {
                runtime.compile("test", source).run(runtime);
            } catch (Throwable e) {
                thrown.set(e);
            }
        }, "recursion", 1024 * 1024);
        thread.setDaemon(true);
        thread.start();
        thread.join(20_000);
        final boolean endless = thread.isAlive();
        assertFalse(endless, "still running");
        return thrown.get();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "function f() { try { f(); } finally { f(); } } f();",
            "function f() { try { f(); } catch (e) { f(); } finally { f(); f(); } } f();",
            "function f() { try { f(); } finally { try { f(); } finally { f(); } } } f();",
            "function f() { try { f(); } finally { [1, 2].map(x -> f()); } } f();",
            "function f() { try { f(); } finally { '${f()}'.expand({f: f}); } } f();"
    })
    void ends(final String source) throws Exception {
        assertInstanceOf(JanitorStackOverflowException.class, run(OutputCatchingTestRuntime.fresh(), source));
    }

    @Test
    void cleaningUpStillWorksOnEveryLevel() throws Exception {
        final OutputCatchingTestRuntime runtime = OutputCatchingTestRuntime.fresh();
        assertEquals("true", runtime.compile("test", "return 1 <= 2;").run(runtime).janitorToString()); // loads the classes for comparisons
        final Throwable error = run(runtime, """
                function cleanup(n) { if (n <= 1500) { print(n); } }
                function f(n) { try { f(n + 1); } finally { cleanup(n); } }
                f(1);
                """);
        assertInstanceOf(JanitorStackOverflowException.class, error);
        final String output = runtime.getAllOutput();
        assertTrue(output.endsWith("\n3\n2\n1\n"), output);
        final int first = Integer.parseInt(output.substring(0, output.indexOf('\n')));
        assertEquals(first, output.lines().count());
    }

    @Test
    void otherErrorsRunEveryFinally() throws Exception {
        final OutputCatchingTestRuntime runtime = OutputCatchingTestRuntime.fresh();
        run(runtime, "for (i from 1 to 2000) { try { try { throw 'x'; } finally { throw 'y'; } } catch (e) { } finally { print(i); } }");
        assertEquals(2000, runtime.getAllOutput().lines().count());
    }

}
