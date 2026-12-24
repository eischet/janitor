// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.api.scopes;


import com.eischet.janitor.api.util.Memoized;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.Unmodifiable;

import java.util.List;

/**
 * A script module.
 * This is a representation of a script file.
 */
public class ScriptSource {
    private static final ScriptSource BUILTIN = new ScriptSource("builtin", "");

    private final @NotNull String name;
    private final @NotNull String source;
    private final @Nullable String origin;
    private final @NotNull Memoized<List<String>> sourceLines;
    private volatile @NotNull List<Location> statementLocations = List.of();

    /**
     * Constructs a new ScriptModule.
     *
     * @param name   the name of the module
     * @param source the source code of the module
     */
    public ScriptSource(final @NotNull String name, final @NotNull String source) {
        this(name, source, null);
    }

    /**
     * Constructs a new ScriptModule that knows where it came from.
     *
     * @param name   the name of the module, for messages and stack traces
     * @param source the source code of the module
     * @param origin where the source came from, e.g. the absolute path of a file, or null; see {@link #getOrigin()}
     */
    public ScriptSource(final @NotNull String name, final @NotNull String source, final @Nullable String origin) {
        this.name = name;
        this.source = source;
        this.origin = origin;
        this.sourceLines = new Memoized<>(() -> List.of(source.split("\r?\n\r?")));
    }

    /**
     * Create a new unnamed ScriptModule.
     *
     * @param source the source code of the module
     * @return the new ScriptModule
     */
    public static @NotNull ScriptSource unnamed(final @NotNull String source) {
        return new ScriptSource("unnamed", source);
    }

    /**
     * Check if the module is the builtin module.
     *
     * @param module the module
     * @return true if the module is the builtin module
     */
    public static boolean isBuiltin(final @Nullable ScriptSource module) {
        return module == BUILTIN;
    }

    /**
     * Get the builtin module.
     *
     * @return the builtin module
     * TODO: I want to move the Builtin module away, into the Environment, where the host has more control over it.
     */
    public static @NotNull ScriptSource builtin() {
        return BUILTIN;
    }

    /**
     * From the list of lines, retrieve the line at the given index.
     *
     * @param lines the list of lines
     * @param line  the index of the line to retrieve
     * @return null on any errors, or else the line at the given index
     */
    public static @Nullable String getLine(final List<String> lines, int line) {
        if (line > lines.size() || line < 1) {
            return null;
        }
        return lines.get(line - 1);
    }

    /**
     * Gets the name of the module.
     *
     * @return the name of the module
     */
    public @NotNull String getName() {
        return name;
    }

    /**
     * Where the source came from, as the host that compiled it put it, e.g. the absolute path of a file.
     * Module resolvers use it to resolve names relative to the importing script: while an import runs,
     * {@code process.getCurrentLocation().getModule()} is the source of the importing script.
     *
     * @return the origin, or null if the host did not give one
     */
    public @Nullable String getOrigin() {
        return origin;
    }

    @Override
    public @NotNull String toString() {
        return name;
    }

    /**
     * Get the source code of the module.
     *
     * @return the source code of the module
     */
    public @NotNull String getSource() {
        return source;
    }

    /**
     * Get the source line at the given line number.
     *
     * @param line the line number
     * @return the source line
     */
    public @Nullable String getSourceLine(final int line) {
        final String text = getLine(sourceLines.get(), line);
        if (text != null && text.trim().equals("{")) {
            return getLine(sourceLines.get(), line - 1) + "\n    " + text;
            // the four space characters make the stack trace align correctly ...
        }
        return text;
    }

    /**
     * Get the first statement of every line on which one starts, in the order of the lines, for debuggers.
     *
     * @return the locations, the same objects that the interpreter reports when it executes the statements; empty if the
     * source was not compiled
     */
    public @NotNull @Unmodifiable List<Location> getStatementLocations() {
        return statementLocations;
    }

    /**
     * Called by the compiler.
     *
     * @param locations the first statement of every line, in the order of the lines
     */
    public void setStatementLocations(final @NotNull List<Location> locations) {
        this.statementLocations = List.copyOf(locations);
    }

}
