// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.features;

import com.eischet.janitor.JanitorTest;
import com.eischet.janitor.runtime.OutputCatchingTestRuntime;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** 0.0 and -0.0 are the same number for all comparisons. NaN equals itself and is greater than everything else. */
class SignedZeroTestCase extends JanitorTest {

    @ParameterizedTest
    @CsvSource(delimiter = ';', value = {
            "0.0 == -0.0; true",
            "-0.0 == 0.0; true",
            "0 == -0.0; true",
            "0.0 != -0.0; false",
            "-0.0 < 0.0; false",
            "0.0 > -0.0; false",
            "0 > -0.0; false",
            "-0.0 < 0; false",
            "-0.0 >= 0.0; true",
            "[0.0].contains(-0.0); true",
            "0.0 / 0.0 == 0.0 / 0.0; true",
            "0.0 / 0.0 > 1.0 / 0.0; true",
            "0.0 / 0.0 == 0.0; false",
            "1.0 / 0.0 == 1.0 / -0.0; false",
            "0.1 < 0.2; true",
            "-0.1 < 0.0; true",
    })
    void comparison(final String expression, final String expected) throws Exception {
        final OutputCatchingTestRuntime runtime = OutputCatchingTestRuntime.fresh();
        runtime.compile("test", "print(" + expression + ");").run(runtime);
        assertEquals(expected + "\n", runtime.getAllOutput());
    }

    /** Equal values keep their order. */
    @Test
    void sorting() throws Exception {
        final OutputCatchingTestRuntime runtime = OutputCatchingTestRuntime.fresh();
        runtime.compile("test", "l = [1, 0.0, -0.0, 0, -1]; l.sort(); print(l);").run(runtime);
        assertEquals("[-1, 0.0, -0.0, 0, 1]\n", runtime.getAllOutput());
    }

}
