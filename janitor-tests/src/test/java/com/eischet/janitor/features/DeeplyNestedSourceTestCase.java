// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.features;

import com.eischet.janitor.JanitorTest;
import com.eischet.janitor.api.RunnableScript;
import com.eischet.janitor.api.errors.compiler.JanitorCompilerException;
import com.eischet.janitor.api.errors.runtime.JanitorRuntimeException;
import com.eischet.janitor.env.FilterScript;
import com.eischet.janitor.runtime.OutputCatchingTestRuntime;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Source code that is nested too deeply is an error in the script; hosts never see a StackOverflowError. */
public class DeeplyNestedSourceTestCase extends JanitorTest {

    static List<String> sources() {
        return List.of(
                "return " + "(".repeat(5000) + "1" + ")".repeat(5000) + ";",
                "return " + "[".repeat(5000) + "]".repeat(5000) + ";",
                "return 1" + " + 1".repeat(20000) + ";",
                "if (true) { ".repeat(5000) + "}".repeat(5000));
    }

    // the usual stack size on servers, whatever the one of the test runner is
    private static <T> T withUsualStack(final Callable<T> call) throws Exception {
        final FutureTask<T> task = new FutureTask<>(call);
        new Thread(null, task, "usual stack", 1024 * 1024).start();
        return task.get();
    }

    private static Exception errorOf(final Callable<?> call) {
        try {
            call.call();
            return null;
        } catch (Exception e) {
            return e;
        }
    }

    @ParameterizedTest
    @MethodSource("sources")
    void compileAndRun(final String source) throws Exception {
        final OutputCatchingTestRuntime runtime = OutputCatchingTestRuntime.fresh();
        final Exception error = withUsualStack(() -> errorOf(() -> runtime.compile("test", source).run(runtime)));
        assertNotNull(error);
        assertTrue(error instanceof JanitorCompilerException || error instanceof JanitorRuntimeException, error.toString());
        assertTrue(error.getMessage().contains("nested"), error.getMessage());
        assertEquals("2", runtime.compile("test", "return ((1 + 1));").run(runtime).janitorToString());
    }

    @ParameterizedTest
    @MethodSource("sources")
    void check(final String source) throws Exception {
        final OutputCatchingTestRuntime runtime = OutputCatchingTestRuntime.fresh();
        final RunnableScript checked = withUsualStack(() -> runtime.checkCompile("test", source));
        // what the compiler can cope with may still be too much for running it
        assertEquals(checked.getCompilerException() == null, checked.getDiagnostics().isEmpty());
    }

    @ParameterizedTest
    @MethodSource("sources")
    void filters(final String source) throws Exception {
        final Exception error = withUsualStack(() -> errorOf(() -> new FilterScript(OutputCatchingTestRuntime.fresh().getEnvironment(), "test", source, null)));
        assertTrue(error == null || error instanceof JanitorCompilerException, String.valueOf(error));
    }

}
