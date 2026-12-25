// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.features;

import com.eischet.janitor.JanitorTest;
import com.eischet.janitor.runtime.OutputCatchingTestRuntime;
import org.intellij.lang.annotations.Language;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** An assignment in a closure changes the variable around its definition, wherever the closure was defined. */
public class ClosureWriteTestCase extends JanitorTest {

    private static String run(final @Language("Janitor") String script) throws Exception {
        final OutputCatchingTestRuntime runtime = OutputCatchingTestRuntime.fresh();
        return runtime.compile("test", script).run(runtime).janitorToString();
    }

    @Test
    void definedInABlock() throws Exception {
        assertEquals("1", run("""
                function make() { n = 0; f = null; if (true) { f = () -> { n = n + 1; return n; }; } f(); return n; }
                return make();
                """));
        assertEquals("[2, 5]", run("""
                function make() { n = 0; m = 0; if (true) { f = () -> { n++; m += 2; }; f(); f(); } return [n, m + 1]; }
                return make();
                """));
    }

    @Test
    void definedInALoop() throws Exception {
        assertEquals("6", run("""
                function make() { sum = 0; for (i from 1 to 3) { f = () -> { sum = sum + i; }; f(); } return sum; }
                return make();
                """));
        assertEquals("6", run("""
                function make(list) { sum = 0; if (true) { list.map(i -> { sum = sum + i; }); } return sum; }
                return make([1, 2, 3]);
                """));
    }

    @Test
    void closureInAClosure() throws Exception {
        assertEquals("3", run("""
                function make() { n = 1; return () -> { return () -> { n = n + 1; return n; }; }; }
                outer = make();
                inner = outer();
                inner();
                return inner();
                """));
    }

    @Test
    void theGlobalVariableOfTheSameNameStaysAsItIs() throws Exception {
        assertEquals("[100, 6]", run("""
                n = 100;
                function make(n) { if (true) { f = () -> { n = n + 1; }; f(); } return n; }
                r = make(5);
                return [n, r];
                """));
    }

}
