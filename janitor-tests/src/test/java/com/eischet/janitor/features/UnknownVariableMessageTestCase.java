// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.features;

import com.eischet.janitor.JanitorTest;
import com.eischet.janitor.api.errors.runtime.JanitorArgumentException;
import com.eischet.janitor.runtime.OutputCatchingTestRuntime;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Counting an unknown variable up or down fails with a message that names the variable. */
public class UnknownVariableMessageTestCase extends JanitorTest {

    @ParameterizedTest
    @ValueSource(strings = {"++unknown;", "--unknown;", "unknown++;", "unknown--;"})
    void theMessageNamesTheVariable(final String source) {
        final OutputCatchingTestRuntime runtime = OutputCatchingTestRuntime.fresh();
        final var e = assertThrows(JanitorArgumentException.class, () -> runtime.compile("test", source).run(runtime));
        assertTrue(e.getMessage().contains("variable not bound: 'unknown'"), e.getMessage());
    }

}
