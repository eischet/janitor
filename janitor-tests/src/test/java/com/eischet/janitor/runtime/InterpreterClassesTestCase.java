// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.runtime;

import com.eischet.janitor.JanitorTest;
import com.eischet.janitor.api.JanitorScriptProcess;
import com.eischet.janitor.toolbox.json.JsonValues;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The list of classes to load before the first script is complete: it breaks when somebody adds a class with a static initializer. */
public class InterpreterClassesTestCase extends JanitorTest {

    private static final String PACKAGE = "com.eischet.janitor.";

    /** What scripts do not use: tools for editors and hosts, tests. */
    private static final List<String> NOT_FOR_SCRIPTS = List.of("repl.", "tooling.", "runtime.TestingRuntime", "helpers.DebugFlag",
            "versioning.Version", "toolbox.memory.Interner", "api.util.TypeScriptEmitter", "runtime.InterpreterClasses");

    @Test
    void theListIsComplete() throws Exception {
        final TreeSet<String> found = new TreeSet<>();
        for (final Class<?> oneOfModule : List.of(JanitorScriptProcess.class, JanitorScript.class, JsonValues.class)) {
            final Path location = Path.of(oneOfModule.getProtectionDomain().getCodeSource().getLocation().toURI());
            if (Files.isDirectory(location)) {
                addClassesWithInitializer(location, found);
            } else {
                try (FileSystem jar = FileSystems.newFileSystem(URI.create("jar:" + location.toUri()), Map.of())) {
                    addClassesWithInitializer(jar.getPath("/"), found);
                }
            }
        }
        found.removeIf(name -> NOT_FOR_SCRIPTS.stream().anyMatch(name::startsWith));
        assertEquals(String.join("\n", found), String.join("\n", new TreeSet<>(InterpreterClasses.WITH_INITIALIZER)));
    }

    private static void addClassesWithInitializer(final Path root, final TreeSet<String> found) throws Exception {
        try (Stream<Path> files = Files.walk(root)) {
            for (final Path file : files.filter(it -> it.toString().endsWith(".class")).toList()) {
                final String name = root.relativize(file).toString().replace('\\', '.').replace('/', '.').replaceFirst("\\.class$", "");
                if (name.startsWith(PACKAGE) && new String(Files.readAllBytes(file), StandardCharsets.ISO_8859_1).contains("<clinit>")) {
                    found.add(name.substring(PACKAGE.length()));
                }
            }
        }
    }

}
