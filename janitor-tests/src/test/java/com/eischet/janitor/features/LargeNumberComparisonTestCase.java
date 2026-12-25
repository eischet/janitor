// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.features;

import com.eischet.janitor.JanitorTest;
import com.eischet.janitor.api.Janitor;
import com.eischet.janitor.api.types.builtin.JNumber;
import com.eischet.janitor.runtime.OutputCatchingTestRuntime;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Ints and floats are compared exactly, also beyond 2^53, where not every int has a float of the same value. */
class LargeNumberComparisonTestCase extends JanitorTest {

    private static String run(final String script) throws Exception {
        final OutputCatchingTestRuntime runtime = OutputCatchingTestRuntime.fresh();
        runtime.compile("test", script).run(runtime);
        return runtime.getAllOutput();
    }

    @ParameterizedTest
    @CsvSource(delimiter = ';', value = {
            "9007199254740993 == 9007199254740992.0; false",
            "9007199254740992.0 == 9007199254740993; false",
            "9007199254740992 == 9007199254740992.0; true",
            "9007199254740993 > 9007199254740992.0; true",
            "9007199254740993 <= 9007199254740992.0; false",
            "9007199254740992.0 < 9007199254740993; true",
            "-9007199254740993 < -9007199254740992.0; true",
            "9223372036854775807 == 9223372036854775807.0; false",
            "9223372036854775807 < 9223372036854775807.0; true",
            "9223372036854775807 < 1.0 / 0.0; true",
            "-9223372036854775807 > -1.0 / 0.0; true",
            "9223372036854775807 < 0.0 / 0.0; true",
            "1 < 1.5; true",
            "-1 > -1.5; true",
            "2 > 1.5; true",
            "0 == -0.0; true",
    })
    void comparison(final String expression, final String expected) throws Exception {
        assertEquals(expected + "\n", run("print(" + expression + ");"));
    }

    @Test
    void theOrderOfElementsDoesNotMatterForSets() throws Exception {
        assertEquals("2 2 2\n", run("""
                a = 9007199254740993; b = 9007199254740992.0; c = 9007199254740992;
                print([a, b, c].toSet().size(), [b, a, c].toSet().size(), [c, a, b].toSet().size());
                """));
    }

    /** The exact values decide, for every pair of numbers around the limits. */
    @Test
    void sameOrderAsTheExactValues() {
        final List<JNumber> numbers = new ArrayList<>();
        for (final long base : new long[]{0, 1L << 52, 1L << 53, 1L << 54, 1L << 62, Long.MAX_VALUE - 3, Long.MIN_VALUE + 3}) {
            for (int i = -3; i <= 3; i++) {
                for (final long value : new long[]{base + i, -(base + i)}) {
                    numbers.add(Janitor.integer(value));
                    numbers.add(Janitor.floatingPoint((double) value));
                    numbers.add(Janitor.floatingPoint((double) value + 0.5));
                }
            }
        }
        for (final JNumber left : numbers) {
            for (final JNumber right : numbers) {
                final int expected = exact(left).compareTo(exact(right));
                assertEquals(expected, Integer.signum(left.compareTo(right)), () -> left + " and " + right);
                assertEquals(expected == 0, left.equals(right), () -> left + " and " + right);
                if (expected == 0) {
                    assertEquals(left.hashCode(), right.hashCode(), () -> left + " and " + right);
                }
            }
        }
    }

    private static BigDecimal exact(final JNumber number) {
        return number.janitorGetHostValue() instanceof Long value ? BigDecimal.valueOf(value) : new BigDecimal(number.toDouble());
    }

}
