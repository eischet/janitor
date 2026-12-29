// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.features;

import com.eischet.janitor.JanitorTest;
import com.eischet.janitor.api.JanitorScriptProcess;
import com.eischet.janitor.api.types.JanitorObject;
import com.eischet.janitor.env.JanitorDefaultEnvironment;
import com.eischet.janitor.runtime.OutputCatchingTestRuntime;
import com.eischet.janitor.toolbox.time.DateTimeUtils;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Scripts run in the time zone of their environment, or in the one the host sets for a run: it decides what "now" and "today" are and
 * how datetimes become points in time. The zones used here are 25 hours apart, so no computer's own zone fits both.
 */
public class TimeZoneTestCase extends JanitorTest {

    private static final ZoneId EAST = ZoneId.of("Pacific/Kiritimati"); // UTC+14
    private static final ZoneId WEST = ZoneId.of("Pacific/Pago_Pago"); // UTC-11
    private static final ZoneId TOKYO = ZoneId.of("Asia/Tokyo"); // UTC+9, no daylight saving time
    private static final ZoneId UTC = ZoneId.of("UTC");

    private static final Consumer<JanitorScriptProcess> NO_SETUP = process -> {
    };

    private static JanitorObject eval(final ZoneId environmentZone, final Consumer<JanitorScriptProcess> setup, final String script) throws Exception {
        final OutputCatchingTestRuntime runtime = OutputCatchingTestRuntime.fresh(env -> ((JanitorDefaultEnvironment) env).setZoneId(environmentZone));
        return runtime.compile("test", script).run(runtime, setup);
    }

    private static void assertIsNow(final ZoneId zone, final JanitorObject result) {
        final Duration off = Duration.between((LocalDateTime) result.janitorGetHostValue(), LocalDateTime.now(zone)).abs();
        assertTrue(off.compareTo(Duration.ofMinutes(1)) < 0, zone + ": off by " + off);
    }

    @Test
    void nowIsTheTimeOfTheEnvironmentsZone() throws Exception {
        assertIsNow(EAST, eval(EAST, NO_SETUP, "return @now;"));
        assertIsNow(WEST, eval(WEST, NO_SETUP, "return @now;"));
    }

    @Test
    void todayIsTheDateOfTheEnvironmentsZone() throws Exception {
        for (final ZoneId zone : new ZoneId[]{EAST, WEST}) {
            final LocalDate before = LocalDate.now(zone);
            final Object today = eval(zone, NO_SETUP, "return @today;").janitorGetHostValue();
            assertTrue(today.equals(before) || today.equals(LocalDate.now(zone)), zone + ": " + today);
        }
    }

    @Test
    void datetimesBecomePointsInTimeInTheEnvironmentsZone() throws Exception {
        // 2024-07-05 08:00 UTC is 1720166400
        assertEquals(1720166400L, eval(UTC, NO_SETUP, "return @2024-07-05-08:00.epoch;").janitorGetHostValue());
        assertEquals(1720166400L, eval(TOKYO, NO_SETUP, "return @2024-07-05-17:00.epoch;").janitorGetHostValue());
        assertEquals(1720166400L, eval(TOKYO, NO_SETUP, "return @2024-07-05-17:00.toEpoch();").janitorGetHostValue());
        assertEquals(LocalDateTime.of(2024, 7, 5, 17, 0), eval(TOKYO, NO_SETUP, "return (1720166400).epoch;").janitorGetHostValue());
        assertEquals(LocalDateTime.of(2024, 7, 5, 8, 0), eval(UTC, NO_SETUP, "return (1720166400).epoch;").janitorGetHostValue());
        assertEquals("08:00", eval(TOKYO, NO_SETUP, "return @2024-07-05-17:00.formatAtTimezone('UTC', 'HH:mm');").janitorToString());
        assertEquals("06 02:00", eval(UTC, NO_SETUP, "return @2024-07-05-17:00.formatAtTimezone('Asia/Tokyo', 'dd HH:mm');").janitorToString());
    }

    @Test
    void theHostCanSetTheZoneOfARun() throws Exception {
        final Consumer<JanitorScriptProcess> inTokyo = process -> process.setZoneId(TOKYO);
        assertEquals(1720166400L, eval(UTC, inTokyo, "return @2024-07-05-17:00.epoch;").janitorGetHostValue());
        assertEquals(LocalDateTime.of(2024, 7, 5, 17, 0), eval(UTC, inTokyo, "return (1720166400).epoch;").janitorGetHostValue());
        assertEquals("08:00", eval(UTC, inTokyo, "return @2024-07-05-17:00.formatAtTimezone('UTC', 'HH:mm');").janitorToString());
        assertIsNow(WEST, eval(EAST, process -> process.setZoneId(WEST), "return @now;"));
        // functions and lambdas of the script run in the same zone
        assertEquals(1720166400L, eval(UTC, inTokyo, "function f() { return [@2024-07-05-17:00].map(d -> d.epoch)[0]; } return f();").janitorGetHostValue());
    }

    @Test
    void withoutASettingTheZoneIsTheOneOfDateTimeUtils() throws Exception {
        final OutputCatchingTestRuntime runtime = OutputCatchingTestRuntime.fresh();
        assertEquals(DateTimeUtils.getZoneId(), runtime.getEnvironment().getZoneId());
        runtime.compile("test", "return 1;").run(runtime, process -> assertEquals(DateTimeUtils.getZoneId(), process.getZoneId()));
        assertIsNow(DateTimeUtils.getZoneId(), runtime.compile("test", "return @now;").run(runtime));
    }

}
