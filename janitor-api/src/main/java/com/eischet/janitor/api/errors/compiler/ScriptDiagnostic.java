// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.api.errors.compiler;

import org.jetbrains.annotations.NotNull;
import java.util.Objects;

/**
 * A problem found while compiling a script, with its position, e.g. for marking it in an editor.
 * <p>
 * Lines start at 1, columns at 0, like ANTLR counts them; the end is exclusive. A line of 0 means that the position is
 * unknown, which happens for errors that the compiler cannot attribute to a part of the script.
 * </p>
 */
public class ScriptDiagnostic {
    private final @NotNull Severity severity;
    private final int line;
    private final int column;
    private final int endLine;
    private final int endColumn;
    private final @NotNull String message;

    /**
     * @param severity how bad it is
     * @param line the first line, starting at 1, or 0 if unknown
     * @param column the first column, starting at 0
     * @param endLine the last line
     * @param endColumn the column after the last character
     * @param message what is wrong, without the position
     */
    public ScriptDiagnostic(final @NotNull Severity severity,
                            final int line,
                            final int column,
                            final int endLine,
                            final int endColumn,
                            final @NotNull String message) {
        this.severity = severity;
        this.line = line;
        this.column = column;
        this.endLine = endLine;
        this.endColumn = endColumn;
        this.message = message;
    }

    /**
     * @return how bad it is
     */
    public @NotNull Severity getSeverity() {
        return severity;
    }

    /**
     * @return the first line, starting at 1, or 0 if unknown
     */
    public int getLine() {
        return line;
    }

    /**
     * @return the first column, starting at 0
     */
    public int getColumn() {
        return column;
    }

    /**
     * @return the last line
     */
    public int getEndLine() {
        return endLine;
    }

    /**
     * @return the column after the last character
     */
    public int getEndColumn() {
        return endColumn;
    }

    /**
     * @return what is wrong, without the position
     */
    public @NotNull String getMessage() {
        return message;
    }

    /** How bad a diagnostic is. */
    public enum Severity {
        /** The script cannot run. */
        ERROR,
        /** The script runs, but probably not as intended. */
        WARNING
    }

    /**
     * Create an error.
     * @param line      the first line, starting at 1, or 0 if unknown
     * @param column    the first column, starting at 0
     * @param endLine   the last line
     * @param endColumn the column after the last character
     * @param message   what is wrong
     * @return the diagnostic
     */
    public static ScriptDiagnostic error(final int line, final int column, final int endLine, final int endColumn, final @NotNull String message) {
        return new ScriptDiagnostic(Severity.ERROR, line, column, endLine, endColumn, message);
    }

    /**
     * Create an error without a known position.
     * @param message what is wrong
     * @return the diagnostic
     */
    public static ScriptDiagnostic error(final @NotNull String message) {
        return new ScriptDiagnostic(Severity.ERROR, 0, 0, 0, 0, message);
    }

    @Override
    public boolean equals(final Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof ScriptDiagnostic that)) {
            return false;
        }
        return Objects.equals(severity, that.severity)
                && line == that.line
                && column == that.column
                && endLine == that.endLine
                && endColumn == that.endColumn
                && Objects.equals(message, that.message);
    }

    @Override
    public int hashCode() {
        return Objects.hash(severity, line, column, endLine, endColumn, message);
    }

    @Override
    public String toString() {
        return "ScriptDiagnostic[severity=" + severity + ", line=" + line + ", column=" + column + ", endLine=" + endLine + ", endColumn=" + endColumn + ", message=" + message + "]";
    }
}
