// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.features;

import com.eischet.janitor.JanitorTest;
import com.eischet.janitor.api.errors.runtime.JanitorRuntimeException;
import com.eischet.janitor.runtime.OutputCatchingTestRuntime;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Whitespace around a number does not matter for toInt, as for toFloat. */
public class ToIntWhitespaceTestCase extends JanitorTest {

    private static String eval(final String script) throws Exception {
        final OutputCatchingTestRuntime runtime = OutputCatchingTestRuntime.fresh();
        return runtime.compile("test", script).run(runtime).janitorToString();
    }

    @Test
    void whitespaceAround() throws Exception {
        assertEquals("42", eval("return ' 42'.toInt();"));
        assertEquals("-42", eval("return '\\t-42 \\r\\n'.toInt();"));
        assertEquals("42", eval("return ' 42 '.int();"));
        assertEquals("0", eval("return ''.toInt();"));
        assertEquals("0", eval("return '  '.toInt();"));
    }

    @Test
    void whitespaceInside() {
        assertThrows(JanitorRuntimeException.class, () -> eval("return '4 2'.toInt();"));
        assertThrows(JanitorRuntimeException.class, () -> eval("return '- 42'.toInt();"));
    }

}
