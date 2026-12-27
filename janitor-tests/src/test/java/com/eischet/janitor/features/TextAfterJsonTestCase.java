// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.features;

import com.eischet.janitor.JanitorTest;
import com.eischet.janitor.api.errors.runtime.JanitorRuntimeException;
import com.eischet.janitor.runtime.OutputCatchingTestRuntime;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** parseJson reads one JSON value; text behind it is an error. */
public class TextAfterJsonTestCase extends JanitorTest {

    private static String eval(final String script) throws Exception {
        final OutputCatchingTestRuntime runtime = OutputCatchingTestRuntime.fresh();
        return runtime.compile("test", script).run(runtime).janitorToString();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "[].parseJson('[1] trash')", "[].parseJson('[1][2]')", "[].parseJson('[1]]')",
            "{}.parseJson('{\"a\": 1} trash')", "{}.parseJson('{\"a\": 1}{\"b\": 2}')", "{}.parseJson('{}}')",
    })
    void errors(final String expression) {
        assertThrows(JanitorRuntimeException.class, () -> eval("return " + expression + ";"));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '`', value = {
            "[].parseJson('[1]  \\n ')|[1]",
            "[].parseJson('[1] // comment')|[1]",
            "[].parseJson('[1,]')|[1]",
            "[].parseJson(\"['a']\").size()|1",
            "{}.parseJson(' {\"a\": 1} ').a|1",
            "[].parseJson('')|[]",
    })
    void allowed(final String expression, final String expected) throws Exception {
        assertEquals(expected, eval("return " + expression + ";"));
    }

}
