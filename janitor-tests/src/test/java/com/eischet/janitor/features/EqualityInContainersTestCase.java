// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.features;

import com.eischet.janitor.JanitorTest;
import com.eischet.janitor.runtime.OutputCatchingTestRuntime;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

/** Inside of lists, maps and sets, and for the keys of maps, values are equal if {@code ==} says so. */
class EqualityInContainersTestCase extends JanitorTest {

    /** Each of them is compared to each other one. */
    private static final List<String> VALUES = List.of(
            "0", "0.0", "-0.0", "1", "1.0", "1.5", "-1", "-1.0", "2", "2.0", "1000000", "1000000.0", "0.0 / 0.0", "1.0 / 0.0", "-1.0 / 0.0",
            "9007199254740991", "9007199254740991.0", "9007199254740992", "9007199254740992.0", "9007199254740993", "9223372036854775807",
            "9223372036854775807.0", "-9223372036854775807", "-9223372036854775807.0",
            "true", "false", "null", "''", "'0'", "'1'", "'1.0'",
            "@2024-03-05", "@2024-03-05-00:00", "@2024-03-05-00:00:01", "@2024-03-06", "@1d", "@24h", "@1h",
            "[]", "[1]", "[1.0]", "[[1]]", "[[1.0]]", "{}", "{a: 1}", "{a: 1.0}", "{a: [1]}", "{a: [1.0]}", "m1", "m2",
            "[1].toSet()", "[1.0].toSet()", "[[1]].toSet()", "[[1.0]].toSet()", "[@2024-03-05]", "[@2024-03-05-00:00]");

    private static String run(final String script) throws Exception {
        final OutputCatchingTestRuntime runtime = OutputCatchingTestRuntime.fresh();
        runtime.compile("test", script).run(runtime);
        return runtime.getAllOutput();
    }

    /** The one rule for all of them, so that no container has an opinion of its own. */
    @Test
    void everyContainerAgreesWithTheOperator() throws Exception {
        assertEquals("", run("""
                m1 = {}; m1[1] = 'x';
                m2 = {}; m2[1.0] = 'x';
                values = [%s];
                function check(name, a, b, expected, actual) {
                    if (expected != actual) {
                        print(name, a, b, 'should be', expected);
                    }
                }
                for (a in values) {
                    for (b in values) {
                        equal = a == b;
                        check('list', a, b, equal, [a] == [b]);
                        check('nested list', a, b, equal, [[a]] == [[b]]);
                        check('map value', a, b, equal, {k: a} == {k: b});
                        check('count', a, b, equal, [a].count(b) == 1);
                        check('contains', a, b, equal, [a].contains(b));
                        check('toSet', a, b, equal, [a, b].toSet().size() == 1);
                        check('set contains', a, b, equal, [a].toSet().contains(b));
                        check('nested toSet', a, b, equal, [[a], [b]].toSet().size() == 1);
                        check('sets', a, b, equal, [a].toSet() == [b].toSet());
                        ma = {}; ma[a] = 1;
                        mb = {}; mb[b] = 1;
                        check('key', a, b, equal, ma.containsKey(b));
                        check('maps with key', a, b, equal, ma == mb);
                        check('containsValue', a, b, equal, {k: a}.containsValue(b));
                    }
                }
                """.formatted(String.join(", ", VALUES))));
    }

    @ParameterizedTest
    @CsvSource(delimiter = ';', value = {
            "[1] == [1.0]; true",
            "[0.0] == [-0.0]; true",
            "[@2024-03-05] == [@2024-03-05-00:00]; true",
            "[1, 1.0, 2].toSet().size(); 2",
            "['1'] == [1]; false",
            "[1.5] == [1]; false",
            "[true] == [1]; false",
    })
    void examples(final String expression, final String expected) throws Exception {
        assertEquals(expected + "\n", run("print(" + expression + ");"));
    }

    /** Like in Java's maps: the key that came first stays, the value is replaced. */
    @Test
    void theFirstKeyStays() throws Exception {
        assertEquals("{1=b}\nb\n{1.0=b}\n{@2024-03-05=b}\n[1]\n", run("""
                m = {}; m[1] = 'a'; m[1.0] = 'b'; print(m); print(m[1]);
                m = {}; m[1.0] = 'a'; m[1] = 'b'; print(m);
                m = {}; m[@2024-03-05] = 'a'; m[@2024-03-05-00:00] = 'b'; print(m);
                print([1, 1.0].toSet());
                """));
    }

    @Test
    void removingWithTheOtherKindOfNumber() throws Exception {
        assertEquals("a\n0\ntrue\n0\n", run("""
                m = {}; m[1] = 'a'; print(m.remove(1.0)); print(m.size());
                s = [1].toSet(); print(s.remove(1.0)); print(s.size());
                """));
    }

    /** Different large numbers stay different keys. */
    @Test
    void largeIntegersStayApart() throws Exception {
        assertEquals("2\n", run("print([9007199254740992, 9007199254740993].toSet().size());"));
    }

    /** The hash codes must spread the usual keys, or maps with many entries become slow. */
    @Test
    void largeMapsAreFast() {
        assertTimeoutPreemptively(Duration.ofSeconds(20), () -> assertEquals("200000\n200000\n50000\n", run("""
                ints = {}; floats = {}; times = {};
                t = @2024-03-05-00:00;
                for (i from 1 to 200000) {
                    ints[i] = i;
                    floats[i * 0.25] = i;
                    if (i <= 50000) { times[t + @1mi * i] = i; }
                }
                hits = 0;
                for (i from 1 to 200000) { if (ints[i * 1.0] == i) { hits += 1; } }
                print(hits); print(floats.size()); print(times.size());
                """)));
    }

}
