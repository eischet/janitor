// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.features;

import com.eischet.janitor.JanitorTest;
import com.eischet.janitor.runtime.OutputCatchingTestRuntime;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** {@code list.count(x)} counts what {@code ==} considers equal, like {@code contains} and {@code remove}. */
class CountEqualElementsTestCase extends JanitorTest {

    @ParameterizedTest
    @CsvSource(delimiter = ';', value = {
            "[1, 2].count(1.0); 1",
            "[1.0, 1, 2, 1.5].count(1); 2",
            "[@2024-03-05, @2024-03-05-00:00].count(@2024-03-05); 2",
            "['1', 1].count(1); 1",
            "[null, 1, null].count(null); 2",
            "[[1], [2], [1]].count([1]); 2",
            "[].count(1); 0",
    })
    void count(final String expression, final String expected) throws Exception {
        final OutputCatchingTestRuntime runtime = OutputCatchingTestRuntime.fresh();
        runtime.compile("test", "print(" + expression + ");").run(runtime);
        assertEquals(expected + "\n", runtime.getAllOutput());
    }

}
