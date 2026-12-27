// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.features;

import com.eischet.janitor.JanitorTest;
import com.eischet.janitor.runtime.OutputCatchingTestRuntime;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** {@code !~} is always the negation of {@code ~}, also for null, which matches no pattern. */
public class NegatedMatchTestCase extends JanitorTest {

    private static String eval(final String script) throws Exception {
        final OutputCatchingTestRuntime runtime = OutputCatchingTestRuntime.fresh();
        return runtime.compile("test", script).run(runtime).janitorToString();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "null !~ 'a'", "null !~ '*'", "'a' !~ null", "null !~ null", "null !~ re/a/", "'b' !~ 'a'", "'b' !~ re/a/",
            "not ('a' !~ 'a')", "not ('a' !~ '*')", "not ('a' !~ re/a/)", "not (null ~ 'a')", "not ('a' ~ null)",
            "['a', null, 'b'].filter(x -> x !~ 'a').size() == 2",
    })
    void isTrue(final String expression) throws Exception {
        assertEquals("true", eval("return " + expression + ";"));
    }

}
