// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.features;

import com.eischet.janitor.JanitorTest;
import com.eischet.janitor.api.errors.runtime.JanitorNativeException;
import com.eischet.janitor.runtime.OutputCatchingTestRuntime;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A loop over a map or set never skips anything silently: adding or removing entries in the loop is an error, no matter where. */
public class ChangeMapInLoopTestCase extends JanitorTest {

    private static String run(final String source) throws Exception {
        final OutputCatchingTestRuntime runtime = OutputCatchingTestRuntime.fresh();
        return runtime.compile("test", source).run(runtime).janitorToString();
    }

    private static void fails(final String source, final String kind) {
        final var e = assertThrows(JanitorNativeException.class, () -> run(source), source);
        assertTrue(e.getMessage().contains("the " + kind + " was changed"), e.getMessage());
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 2, 3, 4})
    void changingAMapAtAnyEntry(final int at) {
        for (final String change : new String[]{"m.remove(k)", "m.remove(1)", "m[9] = 9", "m.put(9, 9)", "m.x = 9", "m.apply({x: 9})", "m.clear()", "m.parseJson('{\"x\": 9}')"}) {
            fails("m = {}; for (i from 1 to 4) { m[i] = i; } n = 0; for (k in m) { n++; if (n == " + at + ") { " + change + "; } }", "map");
        }
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 2, 3, 4})
    void changingASetAtAnyElement(final int at) {
        for (final String change : new String[]{"s.remove(x)", "s.add(9)"}) {
            fails("s = [1, 2, 3, 4].toSet(); n = 0; for (x in s) { n++; if (n == " + at + ") { " + change + "; } }", "set");
        }
    }

    @Test
    void theOnlyEntry() {
        fails("m = {a: 1}; for (k in m) { m.remove(k); }", "map");
        fails("s = [1].toSet(); for (x in s) { s.remove(x); }", "set");
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '`', value = {
            "for (k in m) { m[k] = 7; } return m;                            | {a=7, b=7}",
            "for (k in m) { m.remove(k); break; } return m.size();           | 1",
            "for (k in m) { m.remove('nothing'); } return m;                 | {a=1, b=2}",
            "for (k in m.keys()) { m.remove(k); } return m;                  | {}",
            "for (x in s) { s.add(x); s.remove(9); } return s.size();        | 2",
            "for (x in s.toList()) { s.remove(x); } return s;                | []"
    })
    void whatIsAllowed(final String code, final String expected) throws Exception {
        assertEquals(expected, run("m = {a: 1, b: 2}; s = [1, 2].toSet(); " + code));
    }

    @Test
    void theErrorCanBeCaught() throws Exception {
        assertEquals("caught", run("m = {a: 1}; try { for (k in m) { m.remove(k); } } catch (e) { return 'caught'; }"));
    }
}
