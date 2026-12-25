// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.features;

import com.eischet.janitor.JanitorTest;
import com.eischet.janitor.api.errors.runtime.JanitorNotImplementedException;
import com.eischet.janitor.runtime.OutputCatchingTestRuntime;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** sort() orders values like the operator &lt; does, and fails if that cannot compare them. */
public class ListSortTestCase extends JanitorTest {

    private static String run(final String source) throws Exception {
        final OutputCatchingTestRuntime runtime = OutputCatchingTestRuntime.fresh();
        return runtime.compile("test", source).run(runtime).janitorToString();
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '`', value = {
            "[3, 1, 2]                                        | [1, 2, 3]",
            "[2, 1.5, 1]                                      | [1, 1.5, 2]",
            "['b', 'a', 'B']                                  | [B, a, b]",
            "[]                                               | []"
    })
    void values(final String list, final String expected) throws Exception {
        assertEquals(expected, run("l = " + list + "; l.sort(); return l;"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "[@2024-01-02, @2024-01-01-10:00]",
            "[@2024-01-03, @2024-01-01, @2024-01-02]",
            "[@2024-01-02-10:00, @2024-01-02, @2023-12-31-23:59, @2025-01-01]",
            "[@2d, @1h, @90mi, @1d]"
    })
    void datesAndDurations(final String list) throws Exception {
        assertEquals("true", run("l = " + list + "; n = l.size(); l.sort(); for (i from 1 to n - 1) { if (not (l[i - 1] < l[i])) { return l; } } return l.size() == n;"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"[true, false, true]", "[false, true]", "[1, 'a']", "[[2], [1]]", "[{a: 2}, {a: 1}]", "[1, null]"})
    void whatCannotBeComparedIsAnError(final String list) {
        assertThrows(JanitorNotImplementedException.class, () -> run("l = " + list + "; l.sort(); return l;"));
    }

    @Test
    void aFailedSortLeavesTheListAlone() throws Exception {
        assertEquals("[3, a, 1]", run("l = [3, 'a', 1]; try { l.sort(); } catch (e) { } return l;"));
    }

}
