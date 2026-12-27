// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.features;

import com.eischet.janitor.JanitorTest;
import com.eischet.janitor.api.errors.runtime.JanitorTypeException;
import com.eischet.janitor.runtime.OutputCatchingTestRuntime;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** The difference of a date and a datetime is a duration; the date counts as its midnight. */
public class DateMinusDatetimeTestCase extends JanitorTest {

    private static String eval(final String script) throws Exception {
        final OutputCatchingTestRuntime runtime = OutputCatchingTestRuntime.fresh();
        return runtime.compile("test", script).run(runtime).janitorToString();
    }

    @Test
    void difference() throws Exception {
        assertEquals("true", eval("return @2024-03-05-10:00 - @2024-03-05 == @10h;"));
        assertEquals("true", eval("return @2024-03-06 - @2024-03-05-10:00 == @14h;"));
        assertEquals("true", eval("return @2024-03-05 - @2024-03-05-10:00 == @0s - @10h;"));
        assertEquals("true", eval("return @now - @today < @25h;"));
    }

    @Test
    void sameKindsAsBefore() throws Exception {
        assertEquals("@4d", eval("return @2024-03-05 - @2024-03-01;"));
        assertEquals("@3600s", eval("return @2024-03-05-10:00 - @2024-03-05-09:00;"));
    }

    @Test
    void sumsAreStillErrors() {
        assertThrows(JanitorTypeException.class, () -> eval("return @2024-03-05-10:00 + @2024-03-05;"));
    }

}
