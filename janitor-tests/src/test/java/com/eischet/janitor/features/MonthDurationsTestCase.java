// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.features;

import com.eischet.janitor.JanitorTest;
import com.eischet.janitor.runtime.OutputCatchingTestRuntime;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Months and years stay months and years when durations are added, subtracted, multiplied and divided. */
public class MonthDurationsTestCase extends JanitorTest {

    private static String eval(final String script) throws Exception {
        final OutputCatchingTestRuntime runtime = OutputCatchingTestRuntime.fresh();
        return runtime.compile("test", script).run(runtime).janitorToString();
    }

    @ParameterizedTest
    @CsvSource({
            "@2024-01-31 + @1mo * 2,                 @2024-03-31",
            "@2024-01-31 + 2 * @1mo,                 @2024-03-31",
            "@2024-01-31 + (@1mo + @1mo),            @2024-03-31",
            "@2024-02-29 + @1y * 4,                  @2028-02-29",
            "@2024-02-29 + (@1y + @1mo),             @2025-03-29",
            "@2024-01-31 + @1y / 2,                  @2024-07-31",
            "@2024-03-31 - @1mo * 1,                 @2024-02-29",
            "@2024-03-31 + @1mo * -1,                @2024-02-29",
            "@2024-03-31 - (@3mo - @2mo),            @2024-02-29",
            "@2024-01-31-10:00 + @1mo * 2,           @2024-03-31-10:00:00",
            "@2024-01-31-10:00 + (@1mo + @1h),       @2024-02-29-11:00:00",
            "@2024-01-31 + (@1mo + @1h),             @2024-02-29-01:00:00",
            "@2024-03-31-10:00 - (@1mo + @1h),       @2024-02-29-09:00:00",
            "@2024-01-31 + (@1mo + @1h) * 2,         @2024-03-31-02:00:00",
            "@2024-01-31 + (@1mo + @1h - @1h),       @2024-02-29",
            "@2024-01-31 + (@1mo - @1mo),            @2024-01-31",
    })
    void calendar(final String expression, final String expected) throws Exception {
        assertEquals(expected, eval("return " + expression + ";"));
    }

    @ParameterizedTest
    @CsvSource({
            "@1mo * 2 == @2mo",
            "@1y / 2 == @6mo",
            "@6mo * 2 == @1y",
            "@1mo + @1d > @1mo",
            "@1mo + @1d < @2mo",
            "(@1mo + @1d).seconds == @1mo.seconds + 86400",
            "(@1mo / 2).seconds == 1314873",
            "(@1mo * 1.5).seconds == 3944619",
            "(@1h * 1.5).minutes == 90",
            "(@100mo * 0.29) == @29mo",
    })
    void comparedByTheAverageLength(final String expression) throws Exception {
        assertEquals("true", eval("return " + expression + ";"));
    }

    @Test
    void theTextIsAnExpressionWithTheSameValue() throws Exception {
        assertEquals("@2mo", eval("return @1mo * 2;"));
        assertEquals("@7200s", eval("return @1h * 2;"));
        final String text = eval("return @1mo + @1d;");
        assertEquals("true", eval("return " + text + " == @1mo + @1d;"));
        assertEquals("@2024-02-29-01:00:00", eval("return @2024-01-31 + (" + eval("return @1mo + @1h;") + ");"));
        final String negative = eval("return @1mo - @1h;");
        assertTrue(negative.contains("@1mo"), negative);
    }

    @Test
    void amountsThatAreTooLargeForACalendarDoNotFailBeforeTheyAreUsed() throws Exception {
        assertEquals("false", eval("return @1mo * 1e300 == @1mo;"));
    }

}
