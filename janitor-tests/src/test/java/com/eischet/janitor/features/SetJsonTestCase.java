// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.features;

import com.eischet.janitor.JanitorTest;
import com.eischet.janitor.runtime.OutputCatchingTestRuntime;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Sets in lists and maps are written as JSON arrays. */
public class SetJsonTestCase extends JanitorTest {

    private static String run(final String source) throws Exception {
        final OutputCatchingTestRuntime runtime = OutputCatchingTestRuntime.fresh();
        return runtime.compile("test", source).run(runtime).janitorToString();
    }

    @Test
    void setsAreArrays() throws Exception {
        assertEquals("[[1]]", run("return [[1].toSet()].toJson();"));
        assertEquals("{\"s\":[\"a\"]}", run("return {s: ['a'].toSet()}.toJson();"));
        assertEquals("[[]]", run("return [[].toSet()].toJson();"));
        assertEquals("[[[1],{\"a\":2}]]", run("return [[[1].toSet(), {a: 2}]].toJson();"));
    }

    @Test
    void allElementsAreWritten() throws Exception {
        assertEquals("[1, 2, 3, 4, 5]", run("l = [].parseJson([[5, 3, 1, 2, 4, 3].toSet()].toJson())[0]; l.sort(); return l;"));
    }
}
