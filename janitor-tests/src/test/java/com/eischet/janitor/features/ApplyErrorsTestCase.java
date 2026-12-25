// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.features;

import com.eischet.janitor.JanitorTest;
import com.eischet.janitor.api.errors.runtime.JanitorArgumentException;
import com.eischet.janitor.api.errors.runtime.JanitorNameException;
import com.eischet.janitor.api.errors.runtime.JanitorRuntimeException;
import com.eischet.janitor.api.types.composed.JanitorComposed;
import com.eischet.janitor.api.types.dispatch.DispatchTable;
import com.eischet.janitor.runtime.OutputCatchingTestRuntime;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** apply(map) reports the kind of error that assigning the property would report; a name that cannot be assigned is a name error. */
public class ApplyErrorsTestCase extends JanitorTest {

    private static String run(final String source) throws Exception {
        final OutputCatchingTestRuntime runtime = OutputCatchingTestRuntime.fresh();
        return runtime.compile("test", source).run(runtime).janitorToString();
    }

    private static class Item extends JanitorComposed<Item> {
        public static final DispatchTable<Item> DISPATCH = new DispatchTable<>(Item.class, Item::new);

        static {
            DISPATCH.addStringProperty("title", self -> self.title, (self, value) -> self.title = value);
            DISPATCH.addStringProperty("id", self -> "1");
            DISPATCH.addStringProperty("strict", self -> "", (self, value) -> {
                throw new IllegalStateException("not today");
            });
        }

        private String title = "";

        Item() {
            super(DISPATCH);
        }
    }

    private static JanitorRuntimeException failing(final Item item, final String source) {
        final OutputCatchingTestRuntime runtime = OutputCatchingTestRuntime.fresh();
        return assertThrows(JanitorRuntimeException.class, () -> runtime.compile("test", source).run(runtime, process -> process.bind("item", item)), source);
    }

    @Test
    void aMapInItself() {
        final var e = assertThrows(JanitorArgumentException.class, () -> run("m = {a: 1}; m.apply({x: m});"));
        assertTrue(e.getMessage().contains("a map cannot contain itself"), e.getMessage());
    }

    @Test
    void aFailingSetter() {
        final Item item = new Item();
        final var expected = failing(item, "item.strict = 'x';");
        final var e = failing(item, "item.apply({strict: 'x', title: 'set anyway'});");
        assertEquals(expected.getClass(), e.getClass());
        assertTrue(e.getMessage().contains("not today") && e.getMessage().contains("strict"), e.getMessage());
        assertEquals("set anyway", item.title);
    }

    @Test
    void aWrongType() {
        final Item item = new Item();
        assertEquals(failing(item, "item.title = [1];").getClass(), failing(item, "item.apply({title: [1]});").getClass());
    }

    @Test
    void aNameThatCannotBeAssigned() {
        for (final String map : new String[]{"{id: '2'}", "{unknown: 1}", "{unknown: 1, strict: 'x'}"}) {
            final var e = failing(new Item(), "item.apply(" + map + ");");
            assertEquals(JanitorNameException.class, e.getClass(), map);
        }
    }
}
