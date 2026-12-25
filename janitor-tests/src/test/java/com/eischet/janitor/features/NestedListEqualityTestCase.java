// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.features;

import com.eischet.janitor.JanitorTest;
import com.eischet.janitor.api.Janitor;
import com.eischet.janitor.api.types.builtin.JList;
import com.eischet.janitor.runtime.OutputCatchingTestRuntime;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

/** Lists are equal if their contents are equal, also inside of other lists, maps and sets. */
public class NestedListEqualityTestCase extends JanitorTest {

    private static String run(final String source) throws Exception {
        final OutputCatchingTestRuntime runtime = OutputCatchingTestRuntime.fresh();
        return runtime.compile("test", source).run(runtime).janitorToString();
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '`', value = {
            "[[1]] == [[1]]                                              | true",
            "[[1]] != [[1]]                                              | false",
            "[[1]] == [[2]]                                              | false",
            "[[1, 2]] == [[2, 1]]                                        | false",
            "[[1]] == [[1, 1]]                                           | false",
            "[[[[[['a']]]]]] == [[[[[['a']]]]]]                          | true",
            "{a: [1]} == {a: [1]}                                        | true",
            "{a: [1]} == {a: [2]}                                        | false",
            "[{a: [1]}] == [{a: [1]}]                                    | true",
            "[[1], [2]].count([1])                                       | 1",
            "[[1], [2]].contains([1])                                    | true",
            "[1] in [[1], [2]]                                           | true",
            "[[1], [1]].toSet().size()                                   | 1",
            "[[[1, {a: [2]}]], [[1, {a: [2]}]]].toSet().size()           | 1",
            "[[1], [2]].toSet().size()                                   | 2",
            "[[{a: 1, b: [2]}]].contains([{b: [2], a: 1}])               | true",
            "[[[1, 2].toSet()], [[2, 1].toSet()]].toSet().size()         | 1",
            "[[1]].toSet().contains([1])                                 | true",
            "{a: [1]}.containsValue([1])                                 | true"
    })
    void contentsCount(final String expression, final String expected) throws Exception {
        assertEquals(expected, run("return " + expression + ";"));
    }

    @Test
    void listsAreMapKeys() throws Exception {
        assertEquals("5", run("m = {}; m[[1]] = 5; return m[[1]];"));
        assertEquals("1", run("m = {}; m[[1]] = 5; m[[1]] = 6; return m.size();"));
    }

    @Test
    void manyListsOfMapsAreFast() {
        assertTimeoutPreemptively(Duration.ofSeconds(20), () -> assertEquals("50000",
                run("l = []; for (i from 1 to 50000) { l.add([{id: i, tags: [i]}]); } return l.toSet().size();")));
    }

    @Test
    void hostsSeeTheSameEquality() {
        final JList left = Janitor.list();
        left.add(Janitor.integer(1));
        final JList right = Janitor.list();
        right.add(Janitor.integer(1));
        assertEquals(left, right);
        assertEquals(left.hashCode(), right.hashCode());
        right.add(Janitor.integer(2));
        assertNotEquals(left, right);
    }

    @Test
    void listsThatContainThemselves() throws Exception {
        assertEquals("true", run("a = [1]; a.add(a); b = [1]; b.add(b); return a == b;"));
        assertEquals("false", run("a = [1]; a.add(a); b = [2]; b.add(b); return a == b;"));
        assertEquals("true", run("a = []; a.add({x: a}); b = []; b.add({x: b}); return a == b;"));
        assertEquals("1", run("a = [1]; a.add(a); b = [1]; b.add(b); return [a, b].toSet().size();"));
        assertEquals("1", run("a = []; a.add({x: a}); b = []; b.add({x: b}); return [a, b].toSet().size();"));
    }

}
