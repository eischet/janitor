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

/** A loop over a list never skips elements silently: adding or removing elements in the loop is an error, no matter where. */
public class ChangeListInLoopTestCase extends JanitorTest {

    private static String run(final String source) throws Exception {
        final OutputCatchingTestRuntime runtime = OutputCatchingTestRuntime.fresh();
        return runtime.compile("test", source).run(runtime).janitorToString();
    }

    @ParameterizedTest
    @ValueSource(strings = {"[1]", "[1, 2]", "[1, 2, 3]", "[1, 2, 3, 4]"})
    void removingEveryElement(final String list) {
        fails("l = " + list + "; for (x in l) { l.remove(x); }");
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 2, 3, 4})
    void changingAtAnyElement(final int at) {
        for (final String change : new String[]{"l.remove(x)", "l.add(9)", "l.add(0, 9)", "l.addAll([9])", "l.clear()", "l[0:1] = []", "l.sort()"}) {
            fails("l = [1, 2, 3, 4]; for (x in l) { if (x == " + at + ") { " + change + "; } }");
        }
    }

    private static void fails(final String source) {
        final var e = assertThrows(JanitorNativeException.class, () -> run(source), source);
        assertTrue(e.getMessage().contains("the list was changed"), e.getMessage());
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '`', value = {
            "for (x in l) { if (x == 2) { l.remove(x); break; } } return l;  | [1, 3]",
            "for (x in l.toList()) { l.remove(x); } return l;                | []",
            "for (x in l) { l[0] = 7; } return l;                            | [7, 2, 3]",
            "for (x in l) { l.put(0, 7); } return l;                         | [7, 2, 3]",
            "for (x in l) { l.remove('nothing'); } return l;                 | [1, 2, 3]"
    })
    void whatIsAllowed(final String code, final String expected) throws Exception {
        assertEquals(expected, run("l = [1, 2, 3]; " + code));
    }

    @Test
    void theErrorCanBeCaught() throws Exception {
        assertEquals("caught", run("l = [1, 2]; try { for (x in l) { l.remove(x); } } catch (e) { return 'caught'; }"));
    }

}
