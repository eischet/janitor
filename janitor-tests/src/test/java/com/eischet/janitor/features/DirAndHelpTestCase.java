// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.features;

import com.eischet.janitor.JanitorTest;
import com.eischet.janitor.api.errors.compiler.JanitorCompilerException;
import com.eischet.janitor.api.errors.runtime.JanitorArgumentException;
import com.eischet.janitor.api.errors.runtime.JanitorRuntimeException;
import com.eischet.janitor.api.types.JanitorObject;
import com.eischet.janitor.runtime.OutputCatchingTestRuntime;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * dir(value) lists the members of wrapped values, too (numbers, maps, sets, binary values, regular expressions), now
 * that JanitorWrapper implements HasDispatcher. It used to return an empty list for them.
 */
public class DirAndHelpTestCase extends JanitorTest {

    private static String run(final String source) throws JanitorCompilerException, JanitorRuntimeException {
        final JanitorObject result = OutputCatchingTestRuntime.fresh().compileAndRun("test", source);
        return result.janitorToString();
    }

    @Test
    void dirListsTheMembersOfWrappedValues() throws Exception {
        assertTrue(run("dir(1)").contains("epoch"), run("dir(1)"));
        assertTrue(run("dir(1.5)").contains("int"));
        assertTrue(run("return dir({a: 1});").contains("containsKey"));
        assertTrue(run("dir([1].toSet())").contains("toList"));
        assertTrue(run("dir(\"x\".toBinaryUtf8())").contains("encodeBase64"));
        assertTrue(run("dir(re/x/)").contains("extractAll"));
        assertTrue(run("dir(re/x/.matcher(\"x\"))").contains("find"));
    }

    @Test
    void dirStillWorksForComposedValues() throws Exception {
        assertTrue(run("dir(\"x\")").contains("toUpperCase"));
        assertTrue(run("dir([])").contains("size"));
    }

    @Test
    void valuesWithoutMembers() throws Exception {
        assertEquals("[]", run("dir(true)"));
        assertEquals("[]", run("dir(null)"));
    }

    /** Like in Python: the names of the current scope, without those of the built-in scope such as print. */
    @Test
    void dirWithoutArgumentListsTheVariablesOfTheScript() throws Exception {
        assertEquals("[]", run("dir()"));
        assertEquals("[a, b, f]", run("b = 1; a = 2; function f(x) { return x; } dir()"));
        assertEquals("[collections]", run("import collections; dir()"));
    }

    @Test
    void dirWithoutArgumentIncludesTheBlocksAround() throws Exception {
        assertEquals("[inner, n, names, outer]", run("""
                names = null;
                outer = 1;
                for (n in [1]) {
                    if (true) {
                        inner = 2;
                        names = dir();
                    }
                }
                names"""));
        assertEquals("[outer]", run("outer = 1; if (true) { inner = 2; } dir()"), "the block is over");
    }

    /** In a function, only its own variables count, no matter where it was defined or called. */
    @Test
    void dirWithoutArgumentInFunctions() throws Exception {
        assertEquals("[a, b, c]", run("global = 1; function f(a) { b = 2; if (true) { c = 3; return dir(); } } f(1)"));
        assertEquals("[y]", run("function f(x) { g = y -> dir(); return g(1); } f(1)"));
        assertEquals("[]", run("function g() { return dir(); } function f(x) { return g(); } f(1)"), "not the variables of the caller");
    }

    @Test
    void dirWithoutArgumentIncludesWhatTheHostBinds() throws Exception {
        final OutputCatchingTestRuntime runtime = OutputCatchingTestRuntime.fresh();
        final JanitorObject result = runtime.compile("test", "x = 1; dir()").run(runtime, globals -> globals.bind("customer", "ACME"));
        assertEquals("[customer, x]", result.janitorToString());
    }

    @Test
    void moreThanOneArgumentIsAnError() {
        for (final String call : List.of("dir(1, 2)", "help(1, 2)", "help(print, dir)")) {
            final JanitorArgumentException e = assertThrows(JanitorArgumentException.class, () -> run(call), call);
            assertTrue(e.getMessage().contains("requires between 0 and 1 arguments"), e.getMessage());
        }
    }

    @Test
    void helpForMethodsOfWrappedValues() throws Exception {
        assertEquals("size(): Returns the number of entries.", run("return help({}.size);"));
    }

    /** One line for each function that every script can use, including those of the host. */
    @Test
    void helpWithoutArgumentListsTheBuiltinFunctions() throws Exception {
        final OutputCatchingTestRuntime runtime = OutputCatchingTestRuntime.fresh();
        runtime.getEnvironment().getBuiltinScope()
                .bindF("greet", "greet(name): Says hello.", (process, arguments) -> process.getBuiltins().emptyString())
                .bindF("undocumented", (process, arguments) -> process.getBuiltins().emptyString())
                .bind("answer", 42);
        final List<String> lines = runtime.compileAndRun("test", "function mine() {} help()").janitorToString().lines().toList();
        assertEquals(List.of("assert", "dir", "greet", "help", "print", "undocumented"), lines.stream().map(line -> line.replaceAll("\\(.*", "")).toList());
        assertTrue(lines.contains("greet(name): Says hello."), lines.toString());
        for (final String function : List.of("assert", "dir", "help", "print")) {
            assertTrue(lines.contains(run("help(" + function + ")")), function);
        }
    }

}
