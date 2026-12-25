// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.api.types.builtin;

import com.eischet.janitor.api.types.JConstant;
import com.eischet.janitor.api.types.composed.JanitorComposed;
import com.eischet.janitor.api.types.dispatch.Dispatcher;
import com.eischet.janitor.toolbox.json.api.JsonException;
import com.eischet.janitor.toolbox.json.api.JsonInputStream;
import com.eischet.janitor.toolbox.json.api.JsonOutputStream;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Date;

/**
 * A date object, representing a date in the Gregorian calendar.
 * This is one of the built-in types that Janitor provides automatically.
 */
public class JDate extends JanitorComposed<JDate> implements JConstant {

    public static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private final long date;

    public JDate(final Dispatcher<JDate> dispatcher, final long date) {
        super(dispatcher);
        this.date = date;
    }

    /**
     * Creates a new date value.
     * @param dispatcher the dispatcher for dates
     * @param date the date, in the packed representation used by {@link JDate}
     * @return the new value
     */
    public static JDate newInstance(final Dispatcher<JDate> dispatcher, final long date) {
        return new JDate(dispatcher,  date);
    }

    @Override
    public void writeJson(final JsonOutputStream producer) throws JsonException {
        producer.value(DATE_FORMAT.format(janitorGetHostValue()));
    }

    @Override
    public void readJson(final JsonInputStream stream) throws JsonException {
        throw new JsonException("You cannot read a date from JSON like this because dates are immutable!");
    }

    /**
     * Unpack a date from a compact representation.
     * Turns out that LocalDate and LocalDateTime are real memory hogs when you have millions of them lying around.
     * @param packed the packed date
     * @return the date
     */
    public static LocalDate unpackLocalDate(final long packed) {
        if (packed == 0) {
            return null;
        }
        return LocalDate.of(
            (int) (packed / 100L / 100L / 100L / 100L / 100L),
            (int) (packed / 100L / 100L / 100L / 100L % 100L),
            (int) (packed / 100L / 100L / 100L % 100L)
        );
    }

    /**
     * Pack a date into a compact representation.
     * @param year the year
     * @param month the month
     * @param day the day
     * @return the packed date
     * @see JDate#unpackLocalDate
     */
    public static long packLocalDate(final long year, final long month, final long day) {
        return day * 100L * 100L * 100L +
               month * 100L * 100L * 100L * 100L +
               year * 100L * 100L * 100L * 100L * 100L;
    }

    /**
     * Pack a date into a compact representation.
     * @param ld the date
     * @return the packed date
     * @see JDate#unpackLocalDate
     */
    public static long packLocalDate(final LocalDate ld) {
        if (ld == null) {
            return 0;
        }
        return
            ld.getDayOfMonth() * 100L * 100L * 100L +
            ld.getMonthValue() * 100L * 100L * 100L * 100L +
            ld.getYear() * 100L * 100L * 100L * 100L * 100L;
    }

    @Override
    public @NotNull LocalDate janitorGetHostValue() {
        return unpackLocalDate(date);
    }

    @Override
    public @NotNull String janitorToString() {
        return "@" + DATE_FORMAT.format(janitorGetHostValue());
    }

    @Override
    public boolean janitorIsTrue() {
        return date != 0;
    }

    @Override
    public String toString() {
        return janitorToString();
    }

    @Override
    public boolean equals(final Object o) {
        return o instanceof JDate other && date == other.date || o instanceof JDateTime dateTime && dateTime.isStartOf(this);
    }

    @Override
    public int hashCode() {
        return hash(date);
    }

    /**
     * The hash code of a date or datetime. A date has the same one as the datetime at its midnight, because they are equal.
     * @param packed the internal representation, which is the same for both
     * @return the hash code
     */
    static int hash(final long packed) {
        return 31 + Long.hashCode(packed);
    }

    /**
     * Get the internal representation of the date.
     * @return the internal representation (packed)
     */
    public long getInternalRepresentation() {
        return date;
    }

    @Override
    public @NotNull String janitorClassName() {
        return "date";
    }


    /**
     * Get the year of the date.
     * @return the year
     */
    public long getYear() {
        final LocalDate unpacked = unpackLocalDate(date);
        return unpacked == null ? 0 : unpacked.getYear();
    }

    /**
     * Get the month of the date.
     * @return the month
     */
    public long getMonth() {
        final LocalDate unpacked = unpackLocalDate(date);
        return unpacked == null ? 0 : unpacked.getMonthValue();
    }

    /**
     * Get the day of the month of the date.
     * @return the day of the month
     */
    public long getDayOfMonth() {
        final LocalDate unpacked = unpackLocalDate(date);
        return unpacked == null ? 0 : unpacked.getDayOfMonth();
    }

    /**
     * Convert a JDate to a legacy Java Date.
     * @param date the date
     * @return the legacy Java Date (via java.sql.Date.valueOf)
     */
    public static @Nullable Date toLegacyJavaDate(final @Nullable JDate date) {
        if (date == null) {
            return null;
        }
        return java.sql.Date.valueOf(date.janitorGetHostValue());
    }

    /**
     * Converts a local date to a legacy {@link java.sql.Date}.
     * @param date the date, may be null
     * @return the legacy date, or null if the date is null
     */
    public static @Nullable Date toLegacyJavaDate(final @Nullable LocalDate date) {
        if (date == null) {
            return null;
        }
        return java.sql.Date.valueOf(date);
    }

}
