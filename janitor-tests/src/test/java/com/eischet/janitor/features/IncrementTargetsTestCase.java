// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.features;

import com.eischet.janitor.JanitorTest;
import com.eischet.janitor.api.errors.runtime.JanitorArgumentException;
import com.eischet.janitor.api.errors.runtime.JanitorNotImplementedException;
import com.eischet.janitor.runtime.OutputCatchingTestRuntime;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** ++ and -- count everything that can be assigned to, not only variables, and floats as well as ints. */
public class IncrementTargetsTestCase extends JanitorTest {

    private static String run(final String source) throws Exception {
        final OutputCatchingTestRuntime runtime = OutputCatchingTestRuntime.fresh();
        return runtime.compile("test", source).run(runtime).janitorToString();
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "l = [1, 2]; l[0]++; l[-1]--; return l;                                        | [2, 1]",
            "l = [1]; return [l[0]++, l[0], ++l[0], l[0], l[0]--, --l[0], l[0]];           | [1, 2, 3, 3, 3, 1, 1]",
            "m = {a: 1}; m.a++; m['a']++; ++m.a; return m;                                 | {a=4}",
            "m = {a: {b: [5]}}; m.a.b[0]--; return m;                                      | {a={b=[4]}}",
            "n = 0; m = {a: 1}; function f() { n = n + 1; return m; } f().a++; f()['a']++; return [n, m.a]; | [2, 3]",
            "n = 0; l = [1, 5]; l[n++]++; return [n, l[0], l[1]];                          | [1, 2, 5]",
            "x = 1.5; x++; return x;                                                       | 2.5",
            "x = 1.5; return [x++, x, ++x, x--, --x, x];                                   | [1.5, 2.5, 3.5, 3.5, 1.5, 1.5]",
            "l = [0.5]; l[0]--; return l;                                                  | [-0.5]"
    })
    void counts(final String code, final String expected) throws Exception {
        assertEquals(expected, run(code));
    }

    @ParameterizedTest
    @ValueSource(strings = {"m = {}; m.a++;", "l = ['a']; l[0]++;", "x = null; x++;", "x = 'a'; --x;"})
    void onlyNumbers(final String code) {
        assertThrows(JanitorNotImplementedException.class, () -> run(code));
    }

    @ParameterizedTest
    @ValueSource(strings = {"function f() { return 1; } f()++;", "'a'.length()++;"})
    void onlyWhatCanBeAssigned(final String code) {
        assertThrows(JanitorArgumentException.class, () -> run(code));
    }
}
