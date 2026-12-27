// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.features;

import com.eischet.janitor.JanitorTest;
import com.eischet.janitor.api.errors.runtime.JanitorRuntimeException;
import com.eischet.janitor.runtime.OutputCatchingTestRuntime;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * formatAtTimezone converts from the host's time zone. The datetimes come from points in time (epoch), so that the results do not
 * depend on the time zone of the computer that runs the tests.
 */
public class FormatAtTimezoneTestCase extends JanitorTest {

    private static final String SUMMER = "(1720166400).epoch"; // 2024-07-05 08:00 UTC
    private static final String WINTER = "(1704096000).epoch"; // 2024-01-01 08:00 UTC

    private static String eval(final String script) throws Exception {
        final OutputCatchingTestRuntime runtime = OutputCatchingTestRuntime.fresh();
        return runtime.compile("test", script).run(runtime).janitorToString();
    }

    @Test
    void convertsToTheTimeZone() throws Exception {
        assertEquals("05.07.2024 08:00 +0000", eval("return " + SUMMER + ".formatAtTimezone('UTC', 'dd.MM.yyyy HH:mm Z');"));
        assertEquals("05.07.2024 10:00 +0200", eval("return " + SUMMER + ".formatAtTimezone('Europe/Berlin', 'dd.MM.yyyy HH:mm Z');"));
        assertEquals("01.01.2024 09:00 +0100", eval("return " + WINTER + ".formatAtTimezone('Europe/Berlin', 'dd.MM.yyyy HH:mm Z');"));
        assertEquals("05.07.2024 17:00 +0900", eval("return " + SUMMER + ".formatAtTimezone('Asia/Tokyo', 'dd.MM.yyyy HH:mm Z');"));
        assertEquals("31.12.2023 22:00", eval("return " + WINTER + ".formatAtTimezone('Pacific/Honolulu', 'dd.MM.yyyy HH:mm');"));
    }

    @Test
    void withoutPatternInTheFormatOfTheHost() throws Exception {
        assertEquals(eval("return @2024-07-05-08:00.format();"), eval("return " + SUMMER + ".formatAtTimezone('UTC');"));
        assertEquals(eval("return @2024-07-05-17:00.format();"), eval("return " + SUMMER + ".formatAtTimezone('Asia/Tokyo');"));
    }

    @Test
    void unknownTimeZone() {
        assertThrows(JanitorRuntimeException.class, () -> eval("return @now.formatAtTimezone('Europe/Atlantis');"));
    }

}
