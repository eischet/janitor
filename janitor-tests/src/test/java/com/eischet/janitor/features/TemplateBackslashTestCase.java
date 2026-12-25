// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.features;

import com.eischet.janitor.JanitorTest;
import com.eischet.janitor.api.Janitor;
import com.eischet.janitor.runtime.OutputCatchingTestRuntime;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The text of a template is not source code: its backslashes are no escape sequences, but those in the code of a template are. */
class TemplateBackslashTestCase extends JanitorTest {

    /** Expands a template that comes from outside the script, e.g. from a file or a database. */
    private static String expand(final String template) throws Exception {
        final OutputCatchingTestRuntime runtime = OutputCatchingTestRuntime.fresh();
        return runtime.compile("main", "return template.expand({x: 'a\\\\tb'});")
                .run(runtime, process -> process.bind("template", Janitor.string(template)))
                .janitorToString();
    }

    private static void assertUnchanged(final String template) throws Exception {
        assertEquals(template, expand(template));
    }

    @Test
    void paths() throws Exception {
        assertUnchanged("C:\\temp\\new");
        assertUnchanged("\\\\server\\new");
        assertUnchanged("C:\\temp\\");
    }

    @Test
    void whatWouldBeAnInvalidEscapeSequence() throws Exception {
        assertUnchanged("\\s+ \\d \\u12 \\");
    }

    @Test
    void nextToQuotes() throws Exception {
        assertUnchanged("like 'a\\_b' escape '\\'");
        assertUnchanged("say \\\"hi\\\"");
        assertUnchanged("both \\' and \\\" and ' and \"");
        assertUnchanged("\\'\\\"\\");
    }

    @Test
    void nextToExpressions() throws Exception {
        assertEquals("C:\\new\\a\\tb\\temp", expand("C:\\new\\${x}\\temp"));
    }

    @Test
    void escapeSequencesInTheCodeOfATemplate() throws Exception {
        assertEquals("1\n2\\n", expand("<%= '1\\n2' %>\\n"));
    }

    @Test
    void literalInAScript() throws Exception {
        final OutputCatchingTestRuntime runtime = OutputCatchingTestRuntime.fresh();
        assertEquals("C:\\temp\tx\n", runtime.compile("main", "return 'C:\\\\temp\\tx\\n'.expand({});").run(runtime).janitorToString());
    }

}
