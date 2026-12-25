// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.features;

import com.eischet.janitor.JanitorTest;
import com.eischet.janitor.runtime.OutputCatchingTestRuntime;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** A date counts as midnight when it is compared to a datetime, for {@code ==} as well as for {@code <=}. */
class DateEqualsDatetimeTestCase extends JanitorTest {

    @ParameterizedTest
    @CsvSource(delimiter = ';', value = {
            "@2024-03-05 == @2024-03-05-00:00; true",
            "@2024-03-05-00:00 == @2024-03-05; true",
            "@2024-03-05 != @2024-03-05-00:00; false",
            "@2024-03-05-00:00 != @2024-03-05; false",
            "@2024-03-05-00:00:01 == @2024-03-05; false",
            "@2024-03-05 != @2024-03-05-10:00; true",
            "@2024-03-05 == @2024-03-06-00:00; false",
            "@2024-03-05-00:00 in [@2024-03-05]; true",
            "@2024-03-05 == '@2024-03-05'; false",
            "@2024-03-05 == null; false",
    })
    void equality(final String expression, final String expected) throws Exception {
        final OutputCatchingTestRuntime runtime = OutputCatchingTestRuntime.fresh();
        runtime.compile("test", "print(" + expression + ");").run(runtime);
        assertEquals(expected + "\n", runtime.getAllOutput());
    }

}
