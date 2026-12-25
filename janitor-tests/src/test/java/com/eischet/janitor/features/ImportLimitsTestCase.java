// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.features;

import com.eischet.janitor.JanitorTest;
import com.eischet.janitor.api.Janitor;
import com.eischet.janitor.api.JanitorScriptProcess;
import com.eischet.janitor.api.errors.runtime.JanitorCancelledException;
import com.eischet.janitor.api.errors.runtime.JanitorInstructionLimitExceededException;
import com.eischet.janitor.api.errors.runtime.JanitorTimeLimitExceededException;
import com.eischet.janitor.api.modules.JanitorModuleRegistration;
import com.eischet.janitor.api.modules.ScriptModule;
import com.eischet.janitor.api.modules.ScriptModuleLazy;
import com.eischet.janitor.api.modules.ScriptModulePrecompiled;
import com.eischet.janitor.api.types.functions.JCallable;
import com.eischet.janitor.env.JanitorDefaultEnvironment;
import com.eischet.janitor.runtime.OutputCatchingTestRuntime;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The limits of a run also hold for the code that a module runs when it is imported. */
@Timeout(value = 5, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
class ImportLimitsTestCase extends JanitorTest {

    private static final String ENDLESS = "while (true) { x = 1; }";

    enum Kind {
        PLAIN, LAZY, PRECOMPILED;

        JanitorModuleRegistration module(final String name, final String source, final Consumer<JanitorScriptProcess> bindings) {
            try {
                return switch (this) {
                    case PLAIN -> new ScriptModule(name, source, bindings);
                    case LAZY -> new ScriptModuleLazy(name, source, bindings);
                    case PRECOMPILED -> new ScriptModulePrecompiled(name, OutputCatchingTestRuntime.fresh(), source, bindings);
                };
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        }
    }

    private static Consumer<JanitorScriptProcess> withFunction(final String name, final JCallable function) {
        return module -> module.bind(name, function.asObject(name));
    }

    private static String run(final String script, final Consumer<JanitorScriptProcess> setup, final JanitorModuleRegistration... modules) throws Exception {
        final OutputCatchingTestRuntime runtime = OutputCatchingTestRuntime.fresh(env -> {
            for (final JanitorModuleRegistration module : modules) {
                env.addModule(module);
            }
        });
        runtime.compile("main", script).run(runtime, setup);
        return runtime.getAllOutput();
    }

    @ParameterizedTest
    @EnumSource(Kind.class)
    void runTime(final Kind kind) {
        assertThrows(JanitorTimeLimitExceededException.class,
                () -> run("import endless;", process -> process.setMaxRunTime(Duration.ofMillis(200)), kind.module("endless", ENDLESS, null)));
    }

    @ParameterizedTest
    @EnumSource(Kind.class)
    void instructions(final Kind kind) {
        assertThrows(JanitorInstructionLimitExceededException.class,
                () -> run("import endless;", process -> process.setMaxInstructionCount(10_000), kind.module("endless", ENDLESS, null)));
    }

    @ParameterizedTest
    @EnumSource(Kind.class)
    void cancellation(final Kind kind) {
        final AtomicBoolean token = new AtomicBoolean();
        assertThrows(JanitorCancelledException.class, () -> run("import endless;", process -> process.setCancellation(token),
                kind.module("endless", "cancel(); " + ENDLESS, withFunction("cancel", (process, arguments) -> {
                    token.set(true);
                    return Janitor.NULL;
                }))));
    }

    /** {@code process.cancel()} without a token of the host. */
    @Test
    void cancellingTheProcess() {
        final JanitorScriptProcess[] running = new JanitorScriptProcess[1];
        assertThrows(JanitorCancelledException.class, () -> run("import endless;", process -> running[0] = process,
                Kind.PLAIN.module("endless", "cancel(); " + ENDLESS, withFunction("cancel", (process, arguments) -> {
                    running[0].cancel();
                    return Janitor.NULL;
                }))));
    }

    @Test
    void modulesThatImportModules() {
        assertThrows(JanitorTimeLimitExceededException.class, () -> run("import outer;", process -> process.setMaxRunTime(Duration.ofMillis(200)),
                new ScriptModule("outer", "import endless;", null), new ScriptModule("endless", ENDLESS, null)));
    }

    /** One budget for all: a script cannot get more instructions by spreading its work over modules. */
    @Test
    void theInstructionsOfModulesCount() throws Exception {
        final String work = "x = 0; for (i from 1 to 1000) { x = i; }";
        final Consumer<JanitorScriptProcess> limit = process -> process.setMaxInstructionCount(5_000);
        assertEquals("1000\n", run("import a; print(a.x);", limit, new ScriptModule("a", work, null)));
        assertThrows(JanitorInstructionLimitExceededException.class, () -> run("import a; import b; import c;", limit,
                new ScriptModule("a", work, null), new ScriptModule("b", work, null), new ScriptModule("c", work, null)));
    }

    @Test
    void modulesCannotCatchIt() {
        assertThrows(JanitorTimeLimitExceededException.class, () -> run("import endless;",
                process -> process.setMaxRunTime(Duration.ofMillis(200)), new ScriptModule("endless", "try { " + ENDLESS + " } catch (e) { x = 2; }", null)));
    }

    /** A run that has a higher limit than the environment has it in modules, too. */
    @Test
    void theRunOverridesTheEnvironment() throws Exception {
        final OutputCatchingTestRuntime runtime = OutputCatchingTestRuntime.fresh(env -> {
            ((JanitorDefaultEnvironment) env).setMaxInstructionCount(1_000);
            env.addModule(new ScriptModule("work", "x = 0; for (i from 1 to 1000) { x = i; }", null));
        });
        assertThrows(JanitorInstructionLimitExceededException.class, () -> runtime.compile("main", "import work;").run(runtime));
        runtime.compile("main", "import work; print(work.x);").run(runtime, process -> process.setMaxInstructionCount(100_000));
        assertEquals("1000\n", runtime.getAllOutput());
    }

    /** Native methods derive their own timeouts from it. */
    @Test
    void remainingRunTime() throws Exception {
        final Duration[] remaining = new Duration[2];
        run("import m;", process -> process.setMaxRunTime(Duration.ofSeconds(5)), new ScriptModule("m", "look();", withFunction("look", (process, arguments) -> {
            remaining[0] = process.getRemainingRunTime();
            return Janitor.NULL;
        })));
        assertTrue(remaining[0] != null && remaining[0].compareTo(Duration.ofSeconds(5)) <= 0, "remaining: " + remaining[0]);
        run("import m;", process -> { }, new ScriptModule("m", "look();", withFunction("look", (process, arguments) -> {
            remaining[1] = process.getRemainingRunTime();
            return Janitor.NULL;
        })));
        assertNull(remaining[1]);
    }

    /** The host can still limit a single module more tightly. */
    @Test
    void aModuleWithItsOwnLimit() {
        assertThrows(JanitorInstructionLimitExceededException.class, () -> run("import endless;", process -> process.setMaxRunTime(Duration.ofSeconds(9)),
                new ScriptModule("endless", ENDLESS, module -> module.setMaxInstructionCount(1_000))));
    }

}
