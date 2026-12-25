// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.runtime;

import com.eischet.janitor.api.Janitor;
import com.eischet.janitor.api.RunnableScript;
import com.eischet.janitor.api.errors.runtime.JanitorRuntimeException;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.File;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.FutureTask;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Java never initializes a class again after this has failed. A script that runs out of stack at the first use of a class must not
 * break it for all other scripts.
 */
public class StackOverflowWhileLoadingClassesTestCase {

    @ParameterizedTest
    @ValueSource(strings = {
            "one <= 2",
            "one == 2",
            "[3, one, 2].sort()",
            "[one, 2].map(x -> x * 1.5)",
            "one + 'x'",
            "@1d + @2h",
            "@2024-03-05-10:00 + @1mo",
            "@2024-03-05.format('dd.MM.yyyy')",
            "{a: [one, 'x', null, true]}.toJson()",
            "[].parseJson('[1, 2.5]').size()",
            "'<%= a %>!'.expand({a: one})",
            "'ab12'.replaceAll('[0-9]', '-')",
            "[one, 2, 2].toSet().size()",
            "'x' in ['x']"
    })
    void otherScriptsStillWork(final String expression) throws Exception {
        assertEquals(inFreshJanitor("result", expression), inFreshJanitor("resultAfterOverflow", expression));
    }

    // classes of its own, which nobody has used yet
    private static String inFreshJanitor(final String method, final String expression) throws Exception {
        final List<URL> classPath = new ArrayList<>();
        for (final String entry : System.getProperty("java.class.path").split(File.pathSeparator)) {
            classPath.add(Path.of(entry).toUri().toURL());
        }
        final FutureTask<String> task;
        try (URLClassLoader loader = new URLClassLoader(classPath.toArray(URL[]::new), ClassLoader.getPlatformClassLoader())) {
            task = new FutureTask<>(() -> (String) loader.loadClass(Script.class.getName()).getMethod(method, String.class).invoke(null, expression));
            final Thread thread = new Thread(null, task, "fresh Janitor", 1024 * 1024);
            thread.setContextClassLoader(loader);
            thread.start();
            return task.get();
        }
    }

    /** Runs in the class loader without any used classes. */
    public static class Script {

        public static String result(final String expression) throws Exception {
            final OutputCatchingTestRuntime runtime = OutputCatchingTestRuntime.fresh();
            Janitor.setUserProvider(runtime::getEnvironment);
            return runtime.compile("test", "one = 1; return " + expression + ";").run(runtime).janitorToString();
        }

        public static String resultAfterOverflow(final String expression) throws Exception {
            final OutputCatchingTestRuntime runtime = OutputCatchingTestRuntime.fresh();
            Janitor.setUserProvider(runtime::getEnvironment);
            final RunnableScript script = runtime.compile("test", "one = 1; return " + expression + ";");
            // The first run of all needs far more stack than the later ones, which would hide what this is about.
            runtime.compile("test", "one = 1; return one;").run(runtime);
            runNearTheEndOfTheStack(script, runtime);
            return result(expression);
        }

        // Runs out of stack, and then runs the script with a little more room each time, until there is enough of it. So the
        // stack ends at every place in the script once.
        private static boolean runNearTheEndOfTheStack(final RunnableScript script, final OutputCatchingTestRuntime runtime) {
            boolean done = false;
            try {
                done = runNearTheEndOfTheStack(script, runtime);
            } catch (StackOverflowError e) {
                // this is the end of the stack
            }
            if (!done) {
                try {
                    script.run(runtime);
                    done = true;
                } catch (JanitorRuntimeException | RuntimeException | Error e) {
                    // too little room
                }
            }
            return done;
        }

    }

}
