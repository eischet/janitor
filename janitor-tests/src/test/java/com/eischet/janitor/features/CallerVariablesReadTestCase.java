// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.features;

import com.eischet.janitor.JanitorTest;
import com.eischet.janitor.api.errors.runtime.JanitorNameException;
import com.eischet.janitor.api.modules.ScriptModule;
import com.eischet.janitor.runtime.OutputCatchingTestRuntime;
import org.intellij.lang.annotations.Language;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** A function does not see the local variables of the code that calls it; the globals of the running script stay visible to modules. */
public class CallerVariablesReadTestCase extends JanitorTest {

    private static final String MODULE = """
            function show() { return shared; }
            function template() { return '<%= shared %>'.expand({a: 1}); }
            function call(f) { hidden = 7; return f(); }
            """;

    private static String run(final @Language("Janitor") String script) throws Exception {
        final OutputCatchingTestRuntime runtime = OutputCatchingTestRuntime.fresh(env -> env.addModule(new ScriptModule("tools", MODULE, null)));
        return runtime.compile("test", script).run(runtime, process -> process.bind("fromHost", "host")).janitorToString();
    }

    private static void assertUnknownName(final @Language("Janitor") String script) {
        assertThrows(JanitorNameException.class, () -> run(script));
    }

    @Test
    void localVariableOfTheCaller() {
        assertUnknownName("function f() { return zz; } function g() { zz = 1; return f(); } return g();");
    }

    @Test
    void parameterAndLoopVariableOfTheCaller() {
        assertUnknownName("function f() { return p; } function g(p) { return f(); } return g(1);");
        assertUnknownName("function f() { return i; } for (i from 1 to 3) { f(); }");
        assertUnknownName("function f() { return b; } if (true) { b = 1; f(); }");
    }

    @Test
    void lambdaCalledByAnotherFunction() {
        assertUnknownName("function f(cb) { x2 = 7; return cb(); } return f(() -> x2);");
        assertUnknownName("import tools; return tools.call(() -> hidden);");
    }

    @Test
    void functionOfTheCaller() {
        assertUnknownName("function f() { return helper(); } function g() { helper = () -> 1; return f(); } return g();");
    }

    @Test
    void assignmentThatReadsTheVariable() {
        assertUnknownName("function f() { t += 1; } function g() { t = 1; f(); return t; } return g();");
        assertUnknownName("function f() { t = t + 1; return t; } function g() { t = 1; r = f(); return [t, r]; } return g();");
    }

    @Test
    void localVariableOfTheScriptThatCallsAModule() {
        assertUnknownName("import tools; function g() { shared = 1; return tools.show(); } return g();");
    }

    @Test
    void templateSeesTheVariablesAroundItButNotThoseOfTheCaller() throws Exception {
        assertEquals("1 2", run("o = 1; function f(p) { return '<%= o %> <%= p %>'.expand({a: 1}); } return f(2);"));
        assertUnknownName("function f() { return '<%= zz %>'.expand({a: 1}); } function g() { zz = 1; return f(); } return g();");
    }

    @Test
    void modulesSeeTheGlobalsOfTheScript() throws Exception {
        assertEquals("5", run("import tools; shared = 5; return tools.show();"));
        assertEquals("5", run("import tools; shared = 5; function g() { return tools.template(); } return g();"));
        assertEquals("host", run("import tools; shared = fromHost; return tools.call(() -> tools.show());"));
        assertEquals("6", run("import tools; shared = 5; return '<% shared = 6; %><%= tools.show() %>'.expand({a: 1});"));
        assertEquals("9", run("import tools; return '<%= tools.show() %>'.expand({shared: 9});"));
    }

    @Test
    void globalsDefinedAfterTheFunction() throws Exception {
        assertEquals("[3, 4]", run("function f() { return later; } function g() { return [f(), h()]; } later = 3; function h() { return 4; } return g();"));
    }

}
