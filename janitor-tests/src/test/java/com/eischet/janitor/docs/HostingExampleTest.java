// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.docs;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.tools.ToolProvider;
import java.io.File;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The first example of the hosting chapter works for somebody who copies it, in a JVM where nobody has set up Janitor yet. */
public class HostingExampleTest {

    @Test
    void embeddingInANutshell(@TempDir final Path directory) throws Exception {
        Path root = Path.of("").toAbsolutePath();
        while (!Files.exists(root.resolve("docs/reference/hosting.md"))) {
            root = root.getParent();
        }
        final String text = Files.readString(root.resolve("docs/reference/hosting.md")).replace("\r\n", "\n");
        final int start = text.indexOf("```java\n", text.indexOf("## Embedding in a nutshell")) + "```java\n".length();
        final String example = text.substring(start, text.indexOf("```", start));

        final Path source = directory.resolve("Example.java");
        Files.writeString(source, """
                import com.eischet.janitor.api.*;
                import com.eischet.janitor.api.types.*;
                import com.eischet.janitor.api.types.builtin.*;
                import com.eischet.janitor.api.types.functions.*;
                import com.eischet.janitor.env.*;
                import com.eischet.janitor.runtime.*;
                import java.util.*;
                import java.util.stream.*;
                public class Example {
                    static class Log { void info(String text) { } void warn(String text) { } }
                    public static String run() throws Exception {
                        Log log = new Log();
                        String source = "print(order); return [order.length, 2].size();";
                        String orderObject = "4711";
                        %s
                        return result.janitorToString();
                    }
                }
                """.formatted(example));

        final List<URL> classPath = new ArrayList<>(List.of(directory.toUri().toURL()));
        for (final String entry : System.getProperty("java.class.path").split(File.pathSeparator)) {
            classPath.add(Path.of(entry).toUri().toURL());
        }
        assertEquals(0, ToolProvider.getSystemJavaCompiler().run(null, null, null, "-proc:none", "-cp", System.getProperty("java.class.path"), "-d", directory.toString(), source.toString()));

        // classes of its own, so that the example does not find the environment of the other tests
        final ClassLoader before = Thread.currentThread().getContextClassLoader();
        try (URLClassLoader loader = new URLClassLoader(classPath.toArray(URL[]::new), ClassLoader.getPlatformClassLoader())) {
            Thread.currentThread().setContextClassLoader(loader);
            assertEquals("2", loader.loadClass("Example").getMethod("run").invoke(null));
        } finally {
            Thread.currentThread().setContextClassLoader(before);
        }
    }

}
