// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.features;

import com.eischet.janitor.JanitorTest;
import com.eischet.janitor.api.Janitor;
import com.eischet.janitor.api.JanitorScriptProcess;
import com.eischet.janitor.api.errors.runtime.JanitorCancelledException;
import com.eischet.janitor.api.errors.runtime.JanitorInstructionLimitExceededException;
import com.eischet.janitor.api.errors.runtime.JanitorTimeLimitExceededException;
import com.eischet.janitor.api.types.JanitorObject;
import com.eischet.janitor.api.types.functions.JCallable;
import com.eischet.janitor.env.JanitorDefaultEnvironment;
import com.eischet.janitor.runtime.OutputCatchingTestRuntime;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** The limits of a run also hold for the code in its templates. */
@Timeout(value = 5, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
class TemplateLimitsTestCase extends JanitorTest {

    private static final String ENDLESS = "'<% while (true) { x = 1; } %>'.expand({});";

    private static String run(final String script, final Consumer<JanitorScriptProcess> setup) throws Exception {
        final OutputCatchingTestRuntime runtime = OutputCatchingTestRuntime.fresh();
        runtime.compile("main", script).run(runtime, setup);
        return runtime.getAllOutput();
    }

    @Test
    void runTime() {
        assertThrows(JanitorTimeLimitExceededException.class, () -> run(ENDLESS, process -> process.setMaxRunTime(Duration.ofMillis(200))));
    }

    @Test
    void instructions() {
        assertThrows(JanitorInstructionLimitExceededException.class, () -> run(ENDLESS, process -> process.setMaxInstructionCount(10_000)));
    }

    @Test
    void cancellation() {
        final AtomicBoolean token = new AtomicBoolean();
        assertThrows(JanitorCancelledException.class, () -> run("'<% cancel(); while (true) { x = 1; } %>'.expand({});", process -> {
            process.setCancellation(token);
            process.bind("cancel", cancelling(token));
        }));
    }

    private static JanitorObject cancelling(final AtomicBoolean token) {
        final JCallable cancel = (process, arguments) -> {
            token.set(true);
            return Janitor.NULL;
        };
        return cancel.asObject("cancel");
    }

    @Test
    void templatesInsideOfTemplates() {
        assertThrows(JanitorTimeLimitExceededException.class, () -> run("inner = '<' + '% while (true) { x = 1; } %' + '>'; '<%= inner.expand({}) %>'.expand({inner: inner});",
                process -> process.setMaxRunTime(Duration.ofMillis(200))));
    }

    @Test
    void scriptsCannotCatchIt() {
        assertThrows(JanitorTimeLimitExceededException.class, () -> run("try { " + ENDLESS + " } catch (e) { print('caught'); }",
                process -> process.setMaxRunTime(Duration.ofMillis(200))));
    }

    /** One budget for all: many small templates count like the same code in the script. */
    @Test
    void theInstructionsOfTemplatesCount() throws Exception {
        final String script = "for (i from 1 to 100) { '<% for (k from 1 to 100) { x = k; } %>'.expand({}); } print('done');";
        assertThrows(JanitorInstructionLimitExceededException.class, () -> run(script, process -> process.setMaxInstructionCount(5_000)));
        assertEquals("done\n", run(script, process -> process.setMaxInstructionCount(1_000_000)));
    }

    /** A run that has a higher limit than the environment has it in templates, too. */
    @Test
    void theRunOverridesTheEnvironment() throws Exception {
        final OutputCatchingTestRuntime runtime = OutputCatchingTestRuntime.fresh(env -> ((JanitorDefaultEnvironment) env).setMaxInstructionCount(100));
        final var script = runtime.compile("main", "print('<% for (k from 1 to 1000) { x = k; } %>ok'.expand({}));");
        assertThrows(JanitorInstructionLimitExceededException.class, () -> script.run(runtime));
        script.run(runtime, process -> process.setMaxInstructionCount(100_000));
        assertEquals("ok\n", runtime.getAllOutput());
    }

}
