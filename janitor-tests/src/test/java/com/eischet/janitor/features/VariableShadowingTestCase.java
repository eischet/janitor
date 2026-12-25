// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.features;

import com.eischet.janitor.JanitorTest;
import com.eischet.janitor.runtime.OutputCatchingTestRuntime;
import org.intellij.lang.annotations.Language;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Within a function, its own variables (parameters, loop and catch variables) hide variables of the same name from outside
 * the function, no matter how deeply the code that uses them is nested in blocks.
 */
public class VariableShadowingTestCase extends JanitorTest {

    private static String run(final @Language("Janitor") String script) throws Exception {
        final OutputCatchingTestRuntime runtime = OutputCatchingTestRuntime.fresh();
        return runtime.compile("test", script).run(runtime).janitorToString();
    }

    @Test
    void parameterInANestedBlock() throws Exception {
        assertEquals("2", run("x = 1; function g(x) { return x; }\nreturn g(2);"));
        assertEquals("2", run("x = 1; function g(x) { if (true) { return x; } }\nreturn g(2);"));
        assertEquals("2", run("x = 1; function g(x) { if (true) { while (true) { try { return x; } finally { } } } }\nreturn g(2);"));
    }

    @Test
    void lambdaParameterInANestedBlock() throws Exception {
        assertEquals("[2, 3]", run("x = 1; return [2, 3].map(x -> { if (true) { return x; } });"));
    }

    @Test
    void loopVariableInAFunction() throws Exception {
        assertEquals("6", run("i = 100; function sum() { s = 0; for (i from 1 to 3) { s = s + i; } return s; }\nreturn sum();"));
        assertEquals("6", run("i = 100; function sum(list) { s = 0; for (i in list) { s += i; } return s; }\nreturn sum([1, 2, 3]);"));
    }

    @Test
    void catchVariableInAFunction() throws Exception {
        assertEquals("inner", run("e = {value: 'outer'}; function f() { try { throw 'inner'; } catch (e) { return e.value; } }\nreturn f();"));
    }

    @Test
    void assignmentInANestedBlockChangesTheParameter() throws Exception {
        assertEquals("[1, 5]", run("x = 1; function g(x) { if (true) { x = 5; } return x; }\nr = g(2); return [x, r];"));
        assertEquals("[1, 3]", run("x = 1; function g(x) { if (true) { x++; } return x; }\nr = g(2); return [x, r];"));
        assertEquals("[1, 4]", run("x = 1; function g(x) { if (true) { x += 2; } return x; }\nr = g(2); return [x, r];"));
    }

    @Test
    void parameterOfAClosureHidesTheVariableAroundIt() throws Exception {
        assertEquals("3", run("function outer(x) { return x -> { if (true) { return x; } }; }\nf = outer(2); return f(3);"));
    }

    @Test
    void variablesFromOutsideAreStillSeenAndChanged() throws Exception {
        assertEquals("1", run("x = 1; function g() { if (true) { return x; } }\nreturn g();"));
        assertEquals("5", run("x = 1; function g() { if (true) { x = 5; } }\ng(); return x;"));
        assertEquals("2", run("function counter() { n = 0; return () -> { if (true) { n = n + 1; } return n; }; }\nc = counter(); c(); return c();"));
    }

}
