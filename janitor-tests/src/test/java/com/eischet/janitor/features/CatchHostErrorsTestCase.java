// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.features;

import com.eischet.janitor.JanitorTest;
import com.eischet.janitor.api.errors.compiler.JanitorCompilerException;
import com.eischet.janitor.api.errors.runtime.JanitorRuntimeException;
import com.eischet.janitor.api.types.composed.JanitorComposed;
import com.eischet.janitor.api.types.dispatch.DispatchTable;
import com.eischet.janitor.runtime.OutputCatchingTestRuntime;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Scripts catch the Java errors of the host functions they call, like their own errors, and finally blocks run on every
 * way out of a try statement.
 */
public class CatchHostErrorsTestCase extends JanitorTest {

    /**
     * A host object whose method fails with a plain Java error, as host methods do when they get a value they cannot handle.
     */
    private static class Host extends JanitorComposed<Host> {
        public static final DispatchTable<Host> DISPATCH = new DispatchTable<>(Host::new);

        static {
            DISPATCH.addMethod("failing", (self, process, arguments) -> {
                throw new NullPointerException("host failed");
            });
        }

        Host() {
            super(DISPATCH);
        }
    }

    private static String output(final String source) throws JanitorCompilerException, JanitorRuntimeException {
        final OutputCatchingTestRuntime runtime = OutputCatchingTestRuntime.fresh();
        runtime.compile("test", source).run(runtime, g -> g.bind("host", new Host()));
        return runtime.getAllOutput();
    }

    @Test
    void catchHandlesAJavaErrorOfAHostFunction() throws Exception {
        assertEquals("caught\ntrue\ngoes on\n", output("""
                try {
                    x = host.failing();
                    print("not reached");
                } catch (e) {
                    print("caught");
                    print(e.message.contains("host failed"));
                }
                print("goes on");
                """));
    }

    @Test
    void eachItemOfALoopGetsItsOwnChance() throws Exception {
        assertEquals("1\nskipped 2\n3\n", output("""
                for (i in [1, 2, 3]) {
                    try {
                        if (i == 2) { host.failing(); }
                        print(i);
                    } catch (e) {
                        print("skipped", i);
                    }
                }
                """));
    }

    @Test
    void finallyRunsAfterACaughtJavaError() throws Exception {
        assertEquals("caught\nfinally\n", output("""
                try { host.failing(); } catch (e) { print("caught"); } finally { print("finally"); }
                """));
    }

    @Test
    void finallyRunsOnReturnBreakAndContinue() throws Exception {
        assertEquals("finally return\nfinally break\nfinally continue\nfinally continue\n", output("""
                function f() {
                    try { return 1; } catch (e) { print("no"); } finally { print("finally return"); }
                }
                f();
                for (i in [1, 2]) {
                    try { break; } catch (e) { print("no"); } finally { print("finally break"); }
                }
                for (i in [1, 2]) {
                    try { continue; } catch (e) { print("no"); } finally { print("finally continue"); }
                }
                """));
    }

}
