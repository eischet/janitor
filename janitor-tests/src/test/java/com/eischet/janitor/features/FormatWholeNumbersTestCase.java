// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.features;

import com.eischet.janitor.JanitorTest;
import com.eischet.janitor.api.errors.runtime.JanitorRuntimeException;
import com.eischet.janitor.runtime.OutputCatchingTestRuntime;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Formats for floats like %f also accept whole numbers. The expected texts are those of the same numbers written as floats. */
public class FormatWholeNumbersTestCase extends JanitorTest {

    private static String eval(final String script) throws Exception {
        final OutputCatchingTestRuntime runtime = OutputCatchingTestRuntime.fresh();
        return runtime.compile("test", script).run(runtime).janitorToString();
    }

    private static void same(final String asFloat, final String asInt) throws Exception {
        assertEquals(eval("return " + asFloat + ";"), eval("return " + asInt + ";"));
    }

    @Test
    void wholeNumbers() throws Exception {
        same("'%f'.format(1.0)", "'%f'.format(1)");
        same("'%.2f'.format(1.0)", "'%.2f'.format(1)");
        same("'%,10.1f|%n%%'.format(-1234567.0)", "'%,10.1f|%n%%'.format(-1234567)");
        same("'%e'.format(1500.0)", "'%e'.format(1500)");
        same("'%G'.format(1500.0)", "'%G'.format(1500)");
        same("'%a'.format(3.0)", "'%a'.format(3)");
    }

    @Test
    void mixedArguments() throws Exception {
        same("'%d %.1f %s %d'.format(1, 2.0, 'x', 3)", "'%d %.1f %s %d'.format(1, 2, 'x', 3)");
        same("'%2$.1f %1$d %s'.format(1, 2.0)", "'%2$.1f %1$d %s'.format(1, 2)");
        assertEquals(eval("return '7 ' + '%.1f'.format(7.0) + ' 7';"), eval("return '%1$d %<.1f %<d'.format(7);"));
    }

    @Test
    void largeNumbersAreExact() throws Exception {
        assertEquals("9007199254740993", eval("return '%.0f'.format(9007199254740993);"));
    }

    @Test
    void otherMistakesAreStillErrors() {
        assertThrows(JanitorRuntimeException.class, () -> eval("return '%f'.format('x');"));
        assertThrows(JanitorRuntimeException.class, () -> eval("return '%d'.format(1.5);"));
        assertThrows(JanitorRuntimeException.class, () -> eval("return '%f %f'.format(1);"));
    }

}
