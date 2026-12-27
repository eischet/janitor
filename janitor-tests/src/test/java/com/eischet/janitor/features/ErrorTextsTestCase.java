// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.features;

import com.eischet.janitor.JanitorTest;
import com.eischet.janitor.api.errors.runtime.JanitorRuntimeException;
import com.eischet.janitor.runtime.OutputCatchingTestRuntime;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Error messages are for the authors of scripts: they name types as scripts do, and nothing of the Java code behind them. */
public class ErrorTextsTestCase extends JanitorTest {

    private static final Pattern JAVA = Pattern.compile(
            "\\bJ(?!SON\\b)[A-Z]\\w+|com\\.eischet|\\bjava\\.|\\bclass |<null>|=>|-->|\\bLong\\b|Literal|Identifier|Expression|Assignment|Increment|Decrement|Assignable|@Module|null \\(name");

    private static String errorOf(final String script) throws Exception {
        final OutputCatchingTestRuntime runtime = OutputCatchingTestRuntime.fresh();
        final var compiled = runtime.compile("test", script);
        return assertThrows(JanitorRuntimeException.class, () -> compiled.run(runtime), script).getText();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "return 1 + null;", "return 1 - 'a';", "return [1] * 2;", "return @1d / @1h;", "return 1 < 'a';", "return 1 <= [];",
            "return {} > 1;", "return null >= 1;", "return [1, 'a'].sort();", "return 1 ~ 'a';", "return 1 !~ 'a';", "return 1 in 2;",
            "return -'a';", "return +'a';", "return 1 / 0;",
            "x = 'a'; x++;", "x = {a: 'b'}; x.a--;", "5++;", "++'a';", "'abc'++;", "return unknown++;", "return ++unknown;",
            "5 = 6;", "'a' = 6;", "'abc'.length = 6;", "x = 1; x.y = 2;",
            "m = {}; m.x = m;", "m = {}; m['x'] = m;", "m = {}; m.put('x', m);", "l = [1]; l[0] = l;", "l = [1]; l.add(l);",
            "m = {}; m.apply({x: m});", "x = @today; x.apply({nothing: 1});",
            "return unknown;", "return unknown(1);", "x = 5; return x(1);", "return 'a'.foo;", "return 'a'.foo();", "return [1].foo(2);",
            "return (5).foo;", "return (5).int();", "return null.foo;", "return null.foo();", "return 'abc'.length.foo();",
            "return 'abc'.substring();", "return 'abc'.substring('x');", "return 'abc'.substring(1, 2, 3);", "return 'abc'.startsWith(5);",
            "return 'abc'.startsWith(prefix = 5);", "return 'abc'.toInt();", "return ' 4 2 '.toInt();", "return 'abc'.toFloat();",
            "return 'abc'[10];", "return [1][10];", "return [1]['a'];", "return 'abc'['a'];", "return 'abc'[::0];",
            "return [1].filter(5);", "return [1].map('a');", "return [1].map(5);", "return [3].join(1, 2);", "return 'a'.format(b = 1);",
            "return '%d'.format('x');", "return '%f'.format('x');", "return [].parseJson('{}');", "return {}.parseJson('[1');", "return [].parseJson('[1] x');",
            "for (x in 5) { }", "for (i from 'a' to 3) { }", "for (i from 1 to 2.5) { }",
            "f = (a, b) -> a; return f(1);", "f = a -> a; return f(1, 2);", "f = a -> a; return f(b = 1);",
            "return @now.formatAtTimezone('Nowhere');", "return @today.format('jjj');", "return 'x'.parseDate();", "return print('a', sep = 5);",
            "import nothing;", "assert(false);", "return 'abc'.toBinary('nothing');",
    })
    void withoutJava(final String script) throws Exception {
        final String text = errorOf(script);
        assertFalse(JAVA.matcher(text).find(), script + "\n  " + text);
    }

    @Test
    void examples() throws Exception {
        assertEquals("cannot compare: left=1 [int], right=a [string]", errorOf("return 1 < 'a';"));
        assertEquals("cannot apply ++ to this expression, only to variables, properties and elements", errorOf("5++;"));
        assertEquals("a map cannot contain itself", errorOf("m = {}; m.x = m;"));
        assertEquals("invalid callable: unknown, there is no function with this name (yet)", errorOf("return unknown(1);"));
        assertEquals("invalid callable: x, it is not a function, but: 5 [int]", errorOf("x = 5; return x(1);"));
        assertEquals("member not found: foo; on: 5 [int]", errorOf("return (5).foo;"));
    }

}
