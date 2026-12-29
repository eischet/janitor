// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.features;

import com.eischet.janitor.JanitorTest;
import com.eischet.janitor.api.Janitor;
import com.eischet.janitor.api.types.composed.JanitorComposed;
import com.eischet.janitor.api.types.dispatch.DispatchTable;
import com.eischet.janitor.api.types.dispatch.GenericDispatchTable;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * apply(map) assigns properties, so only objects that have writable properties, or accept assignments of their own like maps,
 * offer it: a module or a read-only object would only list a method that cannot do anything.
 */
public class ApplyMethodTestCase extends JanitorTest {

    private static class Tool extends JanitorComposed<Tool> {
        public static final DispatchTable<Tool> DISPATCH = new DispatchTable<>(Tool.class, Tool::new);

        static {
            DISPATCH.addStringProperty("version", self -> "1.0");
            DISPATCH.addMethod("run", (self, process, args) -> self);
        }

        Tool() {
            super(DISPATCH);
        }
    }

    private static class Mail extends JanitorComposed<Mail> {
        public static final DispatchTable<Mail> DISPATCH = new DispatchTable<>(Mail.class, Mail::new);

        static {
            DISPATCH.addMethod("send", (self, process, args) -> self);
            DISPATCH.addStringProperty("title", self -> self.title, (self, value) -> self.title = value);
        }

        private String title;

        Mail() {
            super(DISPATCH);
        }
    }

    private static class Record extends JanitorComposed<Record> {
        public static final DispatchTable<Record> DISPATCH = new DispatchTable<>(Record.class, Record::new);

        static {
            DISPATCH.addMethod("apply", (self, process, args) -> Janitor.string("own apply"));
            DISPATCH.addStringProperty("name", self -> self.name, (self, value) -> self.name = value);
        }

        private String name;

        Record() {
            super(DISPATCH);
        }
    }

    private static boolean hasApply(final GenericDispatchTable<?> table) {
        return table.getDirectAttributes().stream().anyMatch(attribute -> attribute.getName().equals("apply"));
    }

    @Test
    void objectWithoutWritablePropertiesHasNoApply() {
        assertFalse(hasApply(Tool.DISPATCH));
        assertThrows(Exception.class, () -> evaluate("tool.apply({});", g -> g.bind("tool", new Tool())));
    }

    @Test
    void objectWithWritablePropertiesListsApplyFirst() throws Exception {
        assertEquals("apply", Mail.DISPATCH.getDirectAttributes().getFirst().getName());
        final Mail mail = new Mail();
        evaluate("mail.apply({title: 'Hello'});", g -> g.bind("mail", mail));
        assertEquals("Hello", mail.title);
    }

    @Test
    void ownApplyIsKept() throws Exception {
        assertEquals("own apply", evaluate("return record.apply({name: 'x'});", g -> g.bind("record", new Record())).janitorToString());
    }

    @Test
    void mapsKeepApply() throws Exception {
        assertEquals("{a=1, b=2}", evaluate("m = {a: 0}; m.apply({a: 1, b: 2}); return m;").toString());
    }

    @Test
    void stringsHaveNoApply() {
        assertThrows(Exception.class, () -> evaluate("return 'x'.apply({});"));
    }
}
