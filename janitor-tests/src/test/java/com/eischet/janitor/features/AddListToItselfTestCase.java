// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.features;

import com.eischet.janitor.JanitorTest;
import com.eischet.janitor.runtime.OutputCatchingTestRuntime;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** A list can be appended to itself, which doubles it. */
public class AddListToItselfTestCase extends JanitorTest {

    private static String run(final String source) throws Exception {
        final OutputCatchingTestRuntime runtime = OutputCatchingTestRuntime.fresh();
        return runtime.compile("test", source).run(runtime).janitorToString();
    }

    @Test
    void doublesTheList() throws Exception {
        assertEquals("[1, 2, 1, 2]", run("l = [1, 2]; l.addAll(l); return l;"));
        assertEquals("[]", run("l = []; l.addAll(l); return l;"));
        assertEquals("[1, 2, 3]", run("l = [1]; l.addAll([2, 3]); return l;"));
    }
}
