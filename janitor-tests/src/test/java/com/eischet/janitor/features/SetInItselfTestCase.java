// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.features;

import com.eischet.janitor.JanitorTest;
import com.eischet.janitor.api.errors.runtime.JanitorAbortException;
import com.eischet.janitor.api.errors.runtime.JanitorArgumentException;
import com.eischet.janitor.api.errors.runtime.JanitorRuntimeException;
import com.eischet.janitor.runtime.OutputCatchingTestRuntime;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Sets cannot be put into themselves. If they contain themselves in a roundabout way, using them is an error that scripts can catch. */
public class SetInItselfTestCase extends JanitorTest {

    private static String run(final String source) throws Exception {
        final OutputCatchingTestRuntime runtime = OutputCatchingTestRuntime.fresh();
        return runtime.compile("test", source).run(runtime).janitorToString();
    }

    private static final String CIRCLE = "a = [].toSet(); b = [].toSet(); a.add(b); b.add(a); ";

    @Test
    void theSetItself() throws Exception {
        final var e = assertThrows(JanitorArgumentException.class, () -> run("s = [1].toSet(); s.add(s);"));
        assertTrue(e.getMessage().contains("a set cannot contain itself"), e.getMessage());
        assertEquals("[1]", run("s = [1].toSet(); try { s.add(s); } catch (e) { } return s;"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"return '' + a;", "print(a);", "return [a].toJson();", "return [a].toSet();", "m = {}; m[a] = 1;"})
    void roundaboutWaysAreReportedOnUse(final String use) {
        final var e = assertThrows(JanitorRuntimeException.class, () -> run(CIRCLE + use), use);
        assertTrue(e.getMessage().contains("the set contains itself"), e.getMessage());
        assertFalse(e instanceof JanitorAbortException, use);
    }

    @Test
    void setsWithEqualElementsAreEqual() throws Exception {
        assertEquals("true false 1", run("a = [[1].toSet()].toSet(); b = [[1].toSet()].toSet(); return (a == b) + ' ' + (a == [2].toSet()) + ' ' + [a, b].toSet().size();"));
    }

    @Test
    void hostsCanAlwaysLogThem() throws Exception {
        final OutputCatchingTestRuntime runtime = OutputCatchingTestRuntime.fresh();
        assertTrue(runtime.compile("test", CIRCLE + "return a;").run(runtime).toString().contains("[...]"));
    }
}
