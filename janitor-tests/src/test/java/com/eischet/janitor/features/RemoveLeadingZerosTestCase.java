// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.features;

import com.eischet.janitor.JanitorTest;
import com.eischet.janitor.runtime.OutputCatchingTestRuntime;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** removeLeadingZeros() keeps one zero of a text that consists of zeros. */
public class RemoveLeadingZerosTestCase extends JanitorTest {

    private static String run(final String source) throws Exception {
        final OutputCatchingTestRuntime runtime = OutputCatchingTestRuntime.fresh();
        return runtime.compile("test", source).run(runtime).janitorToString();
    }

    @ParameterizedTest
    @CsvSource({"0, 0", "000, 0", "007, 7", "0070, 70", "7, 7", "00a, a", "'', ''"})
    void keepsTheLastZero(final String text, final String expected) throws Exception {
        assertEquals(expected, run("return '" + text + "'.removeLeadingZeros();"));
    }
}
