// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.features;

import com.eischet.janitor.JanitorTest;
import com.eischet.janitor.api.modules.ScriptModule;
import com.eischet.janitor.runtime.OutputCatchingTestRuntime;
import org.intellij.lang.annotations.Language;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** An assignment in a function never changes a variable of the code that calls it, unless the function is defined there. */
public class CallerVariablesTestCase extends JanitorTest {

    private static final String MODULE = "total = 0; function count(n) { result = n * 2; total = total + n; return result; }";

    private static String run(final @Language("Janitor") String script) throws Exception {
        final OutputCatchingTestRuntime runtime = OutputCatchingTestRuntime.fresh(env -> env.addModule(new ScriptModule("tools", MODULE, null)));
        return runtime.compile("test", script).run(runtime).janitorToString();
    }

    @Test
    void localVariableOfTheCaller() throws Exception {
        assertEquals("[5, 1]", run("""
                function h() { t = 1; return t; }
                function k() { t = 5; r = h(); return [t, r]; }
                return k();
                """));
    }

    @Test
    void parameterAndLoopVariableOfTheCaller() throws Exception {
        assertEquals("[7, 6]", run("""
                function h(n) { if (true) { x = n; i = n; } return n; }
                function k(x) { sum = 0; for (i from 1 to 3) { h(100); sum += i; } return [x, sum]; }
                return k(7);
                """));
    }

    @Test
    void lambdaCalledByAnotherFunction() throws Exception {
        assertEquals("5", run("""
                function k(f) { t = 5; f(); return t; }
                return k(() -> { t = 1; });
                """));
    }

    @Test
    void recursion() throws Exception {
        assertEquals("[3, [2, [1, null]]]", run("""
                function f(n) { if (n == 0) { return null; } own = n; rest = f(n - 1); return [own, rest]; }
                return f(3);
                """));
    }

    @Test
    void globalVariableOfAScriptThatUsesAModule() throws Exception {
        assertEquals("['mine', 6, 3]".replace("'", ""), run("import tools; result = 'mine'; r = tools.count(3); return [result, r, tools.total];"));
    }

    @Test
    void whatTheFunctionIsMeantToChangeStillChanges() throws Exception {
        assertEquals("2", run("n = 1; function h() { n = 2; }\nfunction k() { h(); }\nk(); return n;"));
        assertEquals("1", run("function h() { print = 1; }\nh(); return print;"));
        assertEquals("ab", run("t = 'a'; x = '<% t = \"ab\"; %>'.expand({y: 1}); return t;"));
    }

}
