// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.toolbox.json;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Whole numbers, e.g. long IDs, are read exactly and are written as they were read. */
public class JsonValuesNumbersTestCase {

    @ParameterizedTest
    @ValueSource(longs = {0, 1, -1, 9007199254740993L, -9007199254740993L, Long.MAX_VALUE, Long.MIN_VALUE})
    void wholeNumbers(final long number) throws Exception {
        assertEquals(number, JsonValues.parse(String.valueOf(number)));
    }

    @Test
    void otherNumbers() throws Exception {
        assertEquals(Arrays.asList(1.5, 2.0, 1000.0, 1e300, 9223372036854775808.0), JsonValues.parse("[1.5, 2.0, 1e3, 1e300, 9223372036854775808]"));
    }

    @Test
    void thereAndBack() throws Exception {
        final String json = "{\"id\":9007199254740993,\"list\":[1,-2,0.5]}";
        assertEquals(json, JsonValues.write(JsonValues.parse(json)));
    }

    @Test
    void theAccessorStillReturnsDoubles() throws Exception {
        assertEquals(Double.valueOf(7), JsonValues.number(JsonValues.parse("{\"a\":{\"b\":7}}"), "a", "b"));
    }

}
