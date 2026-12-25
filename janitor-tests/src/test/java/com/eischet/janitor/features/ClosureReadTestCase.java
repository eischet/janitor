// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.features;

import com.eischet.janitor.JanitorTest;
import com.eischet.janitor.runtime.OutputCatchingTestRuntime;
import org.intellij.lang.annotations.Language;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** A closure reads the variables around its definition, no matter who calls it. */
public class ClosureReadTestCase extends JanitorTest {

    private static String run(final @Language("Janitor") String script) throws Exception {
        final OutputCatchingTestRuntime runtime = OutputCatchingTestRuntime.fresh();
        return runtime.compile("test", script).run(runtime).janitorToString();
    }

    @Test
    void calledFromAnotherFunction() throws Exception {
        assertEquals("arg", run("""
                x = 'global';
                function outer(x) { return () -> x; }
                function call(f) { return f(); }
                return call(outer('arg'));
                """));
    }

    @Test
    void variablesOfTheCallerDoNotCount() throws Exception {
        assertEquals("arg", run("""
                function outer(x) { return () -> { if (true) { return x; } }; }
                function call(f, x) { return f(); }
                return call(outer('arg'), 'caller');
                """));
    }

    @Test
    void definedInABlock() throws Exception {
        assertEquals("arg", run("""
                x = 'global';
                function outer(x) { if (true) { return () -> x; } }
                function call(f) { return f(); }
                return call(outer('arg'));
                """));
        assertEquals("arg", run("""
                x = 'global';
                function outer(x) { if (true) { return () -> x; } }
                f = outer('arg');
                return f();
                """));
    }

    @Test
    void closureInAClosure() throws Exception {
        assertEquals("arg", run("""
                x = 'global';
                function outer(x) { return () -> { return () -> x; }; }
                function call(f) { return f(); }
                return call(call(outer('arg')));
                """));
    }

    @Test
    void calledByABuiltInMethod() throws Exception {
        assertEquals("[11, 12]", run("""
                x = 100;
                function adder(x) { return y -> x + y; }
                function apply(list, f) { return list.map(y -> f(y)); }
                return apply([1, 2], adder(10));
                """));
    }

}
