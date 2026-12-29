// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.toolbox.json.api;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;

/**
 * Immutable options that control how a {@link JsonOutputStream} writes JSON.
 */
public class JsonWriteOptions {
    private final @NotNull String indent;
    private final @NotNull NonFinitePolicy nonFinite;
    private final @NotNull EmptyPolicy empty;
    private final boolean omitConfidential;

    /**
     * @param indent one indentation step, e.g. two spaces; the empty string produces compact output
     * @param nonFinite how NaN and infinite numbers are written
     * @param empty which values the {@code pair(...)} and {@code optional(...)} helpers leave out
     * @param omitConfidential true to leave out fields marked as confidential, e.g. passwords, when writing objects; this is up to the writers, the stream itself does not know which fields are confidential
     */
    public JsonWriteOptions(final @NotNull String indent,
                            final @NotNull NonFinitePolicy nonFinite,
                            final @NotNull EmptyPolicy empty,
                            final boolean omitConfidential) {
        Objects.requireNonNull(indent, "indent");
        Objects.requireNonNull(nonFinite, "nonFinite");
        Objects.requireNonNull(empty, "empty");
    
        this.indent = indent;
        this.nonFinite = nonFinite;
        this.empty = empty;
        this.omitConfidential = omitConfidential;
    }

    /**
     * @return one indentation step, e.g. two spaces; the empty string produces compact output
     */
    public @NotNull String getIndent() {
        return indent;
    }

    /**
     * @return how NaN and infinite numbers are written
     */
    public @NotNull NonFinitePolicy getNonFinite() {
        return nonFinite;
    }

    /**
     * @return which values the {@code pair(...)} and {@code optional(...)} helpers leave out
     */
    public @NotNull EmptyPolicy getEmpty() {
        return empty;
    }

    /**
     * @return true to leave out fields marked as confidential, e.g. passwords, when writing objects; this is up to the writers, the stream itself does not know which fields are confidential
     */
    public boolean isOmitConfidential() {
        return omitConfidential;
    }

    /** Compact output, failing on NaN and infinite numbers, writing all values, including confidential ones. */
    public static final JsonWriteOptions COMPACT = new JsonWriteOptions("", NonFinitePolicy.FAIL, EmptyPolicy.WRITE, false);

    /** Like {@link #COMPACT}, but indented by two spaces per level. */
    public static final JsonWriteOptions PRETTY = COMPACT.withIndent("  ");

    /** How NaN and infinite numbers are written. */
    public enum NonFinitePolicy {
        /** Throw a {@link JsonException}, because JSON cannot represent these numbers. */
        FAIL,
        /** Write null instead. */
        NULL,
        /** Write the number as a string, e.g. "NaN" or "Infinity". */
        STRING
    }

    /** Which values the {@code pair(...)} and {@code optional(...)} helpers leave out, together with their key. */
    public enum EmptyPolicy {
        /** pair(...) writes null values; optional(...) leaves out nulls, empty lists and default or empty objects. */
        WRITE,
        /** Like WRITE, but pair(...) leaves out null values, too. */
        OMIT_NULL,
        /** Like OMIT_NULL, but empty strings are left out, too. */
        OMIT_EMPTY
    }

    /**
     * Creates options that write confidential fields.
     * @param indent one indentation step; the empty string produces compact output
     * @param nonFinite how NaN and infinite numbers are written
     * @param empty which values the helpers leave out
     */
    public JsonWriteOptions(final @NotNull String indent, final @NotNull NonFinitePolicy nonFinite, final @NotNull EmptyPolicy empty) {
        this(indent, nonFinite, empty, false);
    }

    /**
     * @return true if the output is indented
     */
    public boolean isPretty() {
        return !indent.isEmpty();
    }

    /**
     * @param indent one indentation step; the empty string produces compact output
     * @return a copy of these options with the given indentation
     */
    public JsonWriteOptions withIndent(final @NotNull String indent) {
        return new JsonWriteOptions(indent, nonFinite, empty, omitConfidential);
    }

    /**
     * @param nonFinite how NaN and infinite numbers are written
     * @return a copy of these options with the given policy
     */
    public JsonWriteOptions withNonFinite(final @NotNull NonFinitePolicy nonFinite) {
        return new JsonWriteOptions(indent, nonFinite, empty, omitConfidential);
    }

    /**
     * @param empty which values the helpers leave out
     * @return a copy of these options with the given policy
     */
    public JsonWriteOptions withEmpty(final @NotNull EmptyPolicy empty) {
        return new JsonWriteOptions(indent, nonFinite, empty, omitConfidential);
    }

    /**
     * @param omitConfidential true to leave out confidential fields, false to write them
     * @return a copy of these options with the given setting
     */
    public JsonWriteOptions withOmitConfidential(final boolean omitConfidential) {
        return new JsonWriteOptions(indent, nonFinite, empty, omitConfidential);
    }

    /**
     * Checks whether the helpers leave out a string value under these options.
     * @param value the value, may be null
     * @return true if the value is left out
     */
    public boolean omits(final @Nullable String value) {
        return switch (empty) {
            case WRITE -> false;
            case OMIT_NULL -> value == null;
            case OMIT_EMPTY -> value == null || value.isEmpty();
        };
    }

    @Override
    public boolean equals(final Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof JsonWriteOptions that)) {
            return false;
        }
        return Objects.equals(indent, that.indent)
                && Objects.equals(nonFinite, that.nonFinite)
                && Objects.equals(empty, that.empty)
                && omitConfidential == that.omitConfidential;
    }

    @Override
    public int hashCode() {
        return Objects.hash(indent, nonFinite, empty, omitConfidential);
    }

    @Override
    public String toString() {
        return "JsonWriteOptions[indent=" + indent + ", nonFinite=" + nonFinite + ", empty=" + empty + ", omitConfidential=" + omitConfidential + "]";
    }
}
