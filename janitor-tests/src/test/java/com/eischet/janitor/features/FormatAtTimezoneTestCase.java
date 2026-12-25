// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.features;

import com.eischet.janitor.JanitorTest;
import com.eischet.janitor.runtime.OutputCatchingTestRuntime;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Without a pattern, formatAtTimezone uses the format of the host, like format does. */
public class FormatAtTimezoneTestCase extends JanitorTest {

    private static String eval(final String script) throws Exception {
        final OutputCatchingTestRuntime runtime = OutputCatchingTestRuntime.fresh();
        return runtime.compile("test", script).run(runtime).janitorToString();
    }

    @Test
    void withoutPattern() throws Exception {
        assertEquals(eval("return @2024-07-05-10:00.format();"), eval("return @2024-07-05-10:00.formatAtTimezone('UTC');"));
    }

    @Test
    void withPattern() throws Exception {
        assertEquals("05.07.2024 10:00 +0200", eval("return @2024-07-05-10:00.formatAtTimezone('Europe/Berlin', 'dd.MM.yyyy HH:mm Z');"));
    }

}
