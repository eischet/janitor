// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.features;

import com.eischet.janitor.JanitorTest;
import com.eischet.janitor.api.errors.runtime.JanitorAbortException;
import com.eischet.janitor.api.errors.runtime.JanitorArgumentException;
import com.eischet.janitor.api.errors.runtime.JanitorAssignmentException;
import com.eischet.janitor.api.errors.runtime.JanitorNativeException;
import com.eischet.janitor.api.errors.runtime.JanitorRuntimeException;
import com.eischet.janitor.runtime.OutputCatchingTestRuntime;
import com.eischet.janitor.api.Janitor;
import com.eischet.janitor.api.types.builtin.JList;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Lists and maps cannot be put into themselves. If they contain themselves in a roundabout way, using them is an error that scripts can catch. */
public class SelfReferenceTestCase extends JanitorTest {

    private static final String LIST = "a = [1]; b = [a]; a.add(b); ";
    private static final String MAP = "a = {}; b = {b: a}; a.a = b; ";
    private static final String MIXED = "a = []; b = {b: a}; a.add(b); ";
    private static final String SET = "a = []; b = [].toSet(); b.add([a]); a.add(b); ";

    private static final JList KEPT = keep();

    private static JList keep() {
        final JList inner = Janitor.list();
        inner.add(Janitor.integer(1));
        final JList outer = Janitor.list();
        outer.add(inner);
        return outer;
    }

    private static String run(final String source) throws Exception {
        final OutputCatchingTestRuntime runtime = OutputCatchingTestRuntime.fresh();
        return runtime.compile("test", source).run(runtime).janitorToString();
    }

    private static void fails(final Class<? extends JanitorRuntimeException> type, final String source, final String message) {
        final JanitorRuntimeException e = assertThrows(type, () -> run(source), source);
        assertTrue(e.getMessage().contains(message), source + ": " + e.getMessage());
        assertFalse(e instanceof JanitorAbortException, source);
    }

    @ParameterizedTest
    @ValueSource(strings = {"l.add(l)", "l.add(0, l)", "l.put(0, l)", "l.addAll([l])", "l.addAll([5, l])"})
    void methodsRejectTheListItself(final String code) throws Exception {
        fails(JanitorArgumentException.class, "l = [1, 2]; " + code + ";", "a list cannot contain itself");
        assertEquals("[1, 2]", run("l = [1, 2]; try { " + code + "; } catch (e) { } return l;"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"l[0] = l", "l[-1] = l", "l[0:1] = [l]", "l[0:1] = [5, l]"})
    void assignmentsRejectTheListItself(final String code) throws Exception {
        fails(JanitorAssignmentException.class, "l = [1, 2]; " + code + ";", "a list cannot contain itself");
        assertEquals("[1, 2]", run("l = [1, 2]; try { " + code + "; } catch (e) { } return l;"));
    }

    @ParameterizedTest
    @CsvSource({"m.put('x'; m), JanitorArgumentException", "m.put(m; 1), JanitorArgumentException", "m.x = m, JanitorAssignmentException",
        "m['x'] = m, JanitorAssignmentException", "m[m] = 1, JanitorAssignmentException", "m.apply({x: m}), JanitorArgumentException"})
    void theMapItself(final String code, final String type) throws Exception {
        final String statement = code.replace(';', ',');
        fails(JanitorRuntimeException.class, "m = {a: 1}; " + statement + ";", "a map cannot contain itself");
        assertEquals(type + " {a=1}", run("m = {a: 1}; try { " + statement + "; } catch (e) { return e.type + ' ' + m; }"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"return '' + a;", "print(a);", "return a.toJson();", "return [a].toSet();", "m = {}; m[a] = 1;", "return [a, 1].join(',');"})
    void roundaboutWaysAreReportedOnUse(final String use) {
        fails(JanitorRuntimeException.class, LIST + use, "the list contains itself");
        fails(JanitorRuntimeException.class, MAP + use, "the map contains itself");
        fails(JanitorRuntimeException.class, MIXED + use, "contains itself");
    }

    @Test
    void setsInBetween() {
        // the set computed the hash of its element before the circle was closed
        fails(JanitorRuntimeException.class, SET + "return '' + a;", "the list contains itself");
        fails(JanitorRuntimeException.class, SET + "return [a].toSet();", "the list contains itself");
    }

    @ParameterizedTest
    @ValueSource(strings = {LIST, MAP, MIXED})
    void comparisons(final String circle) throws Exception {
        final String two = "function circle() { " + circle + "return a; } ";
        fails(JanitorRuntimeException.class, two + "return circle() == circle();", "contains itself");
        assertEquals("true", run(two + "x = circle(); return x == x;"));
        assertEquals("false", run(two + "return circle() == [2, 3, 4];"));
        assertEquals("caught", run(two + "try { return circle() == circle(); } catch (e) { return 'caught'; }"));
    }

    @Test
    void theErrorLeavesNothingBehind() throws Exception {
        assertEquals("[1] {x=[1]} true 1 [[1]]", run(LIST + """
                for (i from 1 to 3) { try { print(a); } catch (e) { } try { a.toJson(); } catch (e) { } try { [a].toSet(); } catch (e) { } }
                l = [1];
                return l + ' ' + {x: l} + ' ' + ([l] == [[1]]) + ' ' + [l, [1]].toSet().size() + ' ' + [l].toJson();
                """));
    }

    @Test
    void aStackOverflowLeavesNothingBehind() throws Exception {
        for (int i = 0; i < 40; i++) {
            final int size = 256 * 1024 + i * 4096;
            final Object[] result = new Object[2];
            final Thread thread = new Thread(null, () -> {
                try {
                    final OutputCatchingTestRuntime runtime = OutputCatchingTestRuntime.fresh();
                    runtime.compile("overflow", "function f() { x = '' + kept; return f(); } f();").run(runtime, process -> process.bind("kept", KEPT));
                } catch (Throwable e) {
                    result[0] = e;
                }
                try {
                    result[1] = KEPT.janitorToString();
                } catch (Throwable e) {
                    result[1] = e;
                }
            }, "small stack", size);
            thread.start();
            thread.join();
            assertInstanceOf(JanitorAbortException.class, result[0]);
            assertEquals("[[1]]", result[1]);
        }
    }

    @Test
    void theSameListTwiceIsNotACircle() throws Exception {
        assertEquals("[[1], [1], {x=[1]}] [[1],[1],{\"x\":[1]}] true", run("l = [1]; o = [l, l, {x: l}]; return o + ' ' + o.toJson() + ' ' + (o == [[1], [1], {x: [1]}]);"));
        assertEquals("[1, 2, 1, 2]", run("l = [1, 2]; l.addAll(l.toList()); return l;"));
    }

    @Test
    void hostsCanAlwaysLogThem() throws Exception {
        final OutputCatchingTestRuntime runtime = OutputCatchingTestRuntime.fresh();
        assertEquals("[1, [[...]]]", runtime.compile("test", LIST + "return a;").run(runtime).toString());
        assertEquals("{...}", runtime.compile("test", MAP + "return a;").run(runtime).toString());
    }

    /** The same as with +, instead of the shortened text that the host sees in its logs. */
    @ParameterizedTest
    @ValueSource(strings = {LIST, MAP, MIXED, SET})
    void format(final String values) {
        fails(JanitorNativeException.class, values + "return '%s'.format(a);", "contains itself");
        fails(JanitorNativeException.class, values + "return '%d %.2s'.format(1, b);", "contains itself");
    }

    /** Containers, functions and other objects have the same text in a format as anywhere else in a script. */
    @ParameterizedTest
    @ValueSource(strings = {"[1, 2.5, 'a', null, true]", "[[1], {a: [2]}]", "{a: 1, b: [@2024-03-05, @1mo]}", "[7].toSet()", "[x -> x, print]",
        "x -> x", "print", "'a'.trim", "@1mo", "@1mo + @1h", "re/a.*/", "null"})
    void formatOfOtherValues(final String value) throws Exception {
        assertEquals(run("x = '' + (" + value + "); return '%s|%12s|%.3s|%S'.format(x, x, x, x);"),
            run("x = " + value + "; return '%s|%12s|%.3s|%S'.format(x, x, x, x);"));
    }

    /** The host value of a function is an object of some Java class, whose name is of no use to scripts. */
    @ParameterizedTest
    @CsvSource(delimiter = ';', value = {"x -> x; function lambda(x)", "print; [function print]", "f; function f(a, b)"})
    void textOfFunctions(final String function, final String text) throws Exception {
        final String definition = "function f(a, b) { } x = " + function + "; ";
        assertEquals(text, run(definition + "return '' + x;"));
        assertEquals(text, run(definition + "return '%s'.format(x);"));
        assertEquals(text, run(definition + "x = '' + [x]; return x[1:-1];"));
    }

}
