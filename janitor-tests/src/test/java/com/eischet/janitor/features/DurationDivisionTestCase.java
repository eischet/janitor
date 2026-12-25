// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.features;

import com.eischet.janitor.JanitorTest;
import com.eischet.janitor.api.errors.runtime.JanitorArithmeticException;
import com.eischet.janitor.runtime.OutputCatchingTestRuntime;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Dividing a duration by zero is an error, like dividing an int. */
public class DurationDivisionTestCase extends JanitorTest {

    private static String run(final String source) throws Exception {
        final OutputCatchingTestRuntime runtime = OutputCatchingTestRuntime.fresh();
        return runtime.compile("test", source).run(runtime).janitorToString();
    }

    @ParameterizedTest
    @ValueSource(strings = {"return @1d / 0;", "return @1d / 0.0;", "return @1d / -0.0;", "return @0d / 0;", "d = @1d; d /= 0;", "return 1 / 0;"})
    void byZero(final String code) {
        assertThrows(JanitorArithmeticException.class, () -> run(code));
    }

    @Test
    void byOtherNumbers() throws Exception {
        assertEquals("true true", run("return (@1d / 2 == @12h) + ' ' + (@1d / 0.5 == @2d);"));
    }
}
