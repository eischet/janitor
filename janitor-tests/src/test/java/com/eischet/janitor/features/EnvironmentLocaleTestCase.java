// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.features;

import com.eischet.janitor.JanitorTest;
import com.eischet.janitor.env.JanitorDefaultEnvironment;
import com.eischet.janitor.runtime.OutputCatchingTestRuntime;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Texts of a script do not depend on the locale of the Java VM if the environment has one. */
public class EnvironmentLocaleTestCase extends JanitorTest {

    private static String eval(final Locale locale, final String script) throws Exception {
        final OutputCatchingTestRuntime runtime = OutputCatchingTestRuntime.fresh(env -> ((JanitorDefaultEnvironment) env).setLocale(locale));
        return runtime.compile("test", script).run(runtime).janitorToString();
    }

    private static void check(final String french, final String german, final String english, final String expression) throws Exception {
        assertEquals(french, eval(Locale.FRANCE, "return " + expression + ";"));
        assertEquals(german, eval(Locale.GERMANY, "return " + expression + ";"));
        assertEquals(english, eval(Locale.US, "return " + expression + ";"));
    }

    @Test
    void numbers() throws Exception {
        check("1,50", "1,50", "1.50", "'%.2f'.format(1.5)");
        check("2,0", "2,0", "2.0", "'%.1f'.format(2)");
    }

    @Test
    void names() throws Exception {
        check("mars", "März", "March", "@2024-03-05.format('MMMM')");
        check("mardi", "Dienstag", "Tuesday", "@2024-03-05.string('EEEE')");
        check("mardi mars", "Dienstag März", "Tuesday March", "@2024-03-05-10:00.format('EEEE MMMM')");
        check("mars", "März", "March", "@2024-03-15-10:00.formatAtTimezone('UTC', 'MMMM')");
    }

    @Test
    void parsing() throws Exception {
        assertEquals("@2024-03-05", eval(Locale.FRANCE, "return '5 mars 2024'.parseDate('d MMMM yyyy');"));
        assertEquals("@2024-03-05", eval(Locale.GERMANY, "return '5 März 2024'.parseDate('d MMMM yyyy');"));
        assertEquals("@2024-03-05-10:00:00", eval(Locale.US, "return '5 March 2024 10:00'.parseDateTime('d MMMM yyyy HH:mm');"));
        assertEquals("null", eval(Locale.US, "return '5 mars 2024'.parseDate('d MMMM yyyy');"));
    }

    @Test
    void theDefaultIsThatOfTheJavaVm() throws Exception {
        final String month = DateTimeFormatter.ofPattern("MMMM", Locale.getDefault(Locale.Category.FORMAT)).format(LocalDate.of(2024, 3, 5));
        assertEquals(month, eval(null, "return @2024-03-05.format('MMMM');"));
        assertEquals("%.2f".formatted(1.5), eval(null, "return '%.2f'.format(1.5);"));
    }

}
