// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.features;

import com.eischet.janitor.JanitorTest;
import com.eischet.janitor.api.Janitor;
import com.eischet.janitor.api.types.builtin.JFloat;
import com.eischet.janitor.runtime.OutputCatchingTestRuntime;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

/** Reading JSON does not change whole numbers, e.g. long IDs. */
public class JsonLargeNumbersTestCase extends JanitorTest {

    private static String run(final String source) throws Exception {
        final OutputCatchingTestRuntime runtime = OutputCatchingTestRuntime.fresh();
        return runtime.compile("test", source).run(runtime).janitorToString();
    }

    @ParameterizedTest
    @ValueSource(strings = {"9007199254740993", "-9007199254740993", "9223372036854775807", "-9223372036854775808", "0", "42"})
    void wholeNumbersAreExact(final String number) throws Exception {
        assertEquals("[" + number + "]", run("return [].parseJson('[" + number + "]');"));
        assertEquals(number, run("return {}.parseJson('{\"id\": " + number + "}').id;"));
        assertEquals("[" + number + "]", run("return [].parseJson('[" + number + "]').toJson();"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"9223372036854775808", "-9223372036854775809", "123456789012345678901234567890"})
    void numbersBeyondTheIntegersBecomeFloats(final String number) throws Exception {
        assertEquals(Double.toString(Double.parseDouble(number)), run("return [].parseJson('[" + number + "]')[0];"));
    }

    @Test
    void otherNumbersStayAsTheyWere() throws Exception {
        assertEquals("[1, 1000, 1.5, 0]", run("return [].parseJson('[1.0, 1e3, 1.5, -0]');"));
    }

    @Test
    void largeDoublesOfTheHostBecomeFloats() {
        assertInstanceOf(JFloat.class, Janitor.numeric(1e19));
        assertInstanceOf(JFloat.class, Janitor.numeric(0x1p63));
        assertInstanceOf(JFloat.class, Janitor.numeric(-0x1p63));
    }

}
