// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.features;

import com.eischet.janitor.JanitorTest;
import com.eischet.janitor.runtime.OutputCatchingTestRuntime;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** A lambda with an empty pair of braces has an empty block and returns null; an empty map needs parentheses. */
public class EmptyLambdaBlockTestCase extends JanitorTest {

    private static String eval(final String script) throws Exception {
        final OutputCatchingTestRuntime runtime = OutputCatchingTestRuntime.fresh();
        return runtime.compile("test", script).run(runtime).janitorToString();
    }

    @Test
    void emptyBlock() throws Exception {
        assertEquals("null", eval("f = x -> { }; return f(1);"));
        assertEquals("null", eval("f = () -> {}; return f();"));
        assertEquals("null", eval("f = (a, b) -> { /* nothing */ }; return f(1, 2);"));
        assertEquals("[null, null]", eval("return [1, 2].map(x -> {});"));
    }

    @Test
    void maps() throws Exception {
        assertEquals("{}", eval("f = x -> ({}); return f(1);"));
        assertEquals("1", eval("f = x -> {a: x}; return f(1).a;"));
        assertEquals("0", eval("f = x -> {}.size(); return f(1);"));
    }

}
