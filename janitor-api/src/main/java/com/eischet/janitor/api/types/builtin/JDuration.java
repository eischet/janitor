// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.api.types.builtin;

import com.eischet.janitor.api.JanitorScriptProcess;
import com.eischet.janitor.api.types.JConstant;
import com.eischet.janitor.api.types.JanitorObject;
import com.eischet.janitor.api.types.composed.JanitorComposed;
import com.eischet.janitor.api.types.dispatch.Dispatcher;
import org.jetbrains.annotations.NotNull;

import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalUnit;

/**
 * A duration object, representing a time span.
 * Months and seconds are kept apart, because months have different lengths: added to a date, @1mo * 2 is two calendar months. Where only
 * the length counts, e.g. for comparisons, a month has its average length, i.e. a year has 365.2425 days.
 * This is one of the built-in types that Janitor provides automatically.
 */
public class JDuration extends JanitorComposed<JDuration> implements JConstant, Comparable<JDuration> {

    /** The average length of a month, as in {@link ChronoUnit#MONTHS}. */
    private static final long SECONDS_PER_MONTH = 2_629_746;
    /** Beyond this, a product counts as a mere length; no calendar has that many months. */
    private static final double MAX_MONTHS = 1e11;

    private final long amount;
    private final JDurationKind unit;
    private final long months;
    private final long seconds;

    /**
     * Create a new JDuration.
     * @param amount the amount
     * @param unit the unit
     */
    public JDuration(final Dispatcher<JDuration> dispatcher, final long amount, final JDurationKind unit) {
        super(dispatcher);
        this.amount = amount;
        this.unit = unit;
        this.months = switch (unit) {
            case YEARS -> 12 * amount;
            case MONTHS -> amount;
            default -> 0;
        };
        this.seconds = months != 0 ? 0 : unit.unit.getDuration().toSeconds() * amount;
    }

    /**
     * Creates a duration of months and seconds, which no single unit can express.
     */
    private JDuration(final Dispatcher<JDuration> dispatcher, final long months, final long seconds) {
        super(dispatcher);
        this.months = months;
        this.seconds = seconds;
        this.amount = toSeconds();
        this.unit = JDurationKind.SECONDS;
    }

    private static JDuration of(final JanitorScriptProcess process, final Dispatcher<JDuration> dispatcher, final long months, final long seconds) {
        if (months == 0) {
            return process.getBuiltins().duration(seconds, JDurationKind.SECONDS);
        }
        if (seconds == 0) {
            return process.getBuiltins().duration(months, JDurationKind.MONTHS);
        }
        return new JDuration(dispatcher, months, seconds);
    }

    /**
     * @return true if this duration has both months and seconds, e.g. @1mo + @1h
     */
    private boolean isMixed() {
        return months != 0 && seconds != 0;
    }

    /**
     * Get the duration in seconds. A month counts with its average length.
     * @return the duration in seconds
     */
    public long toSeconds() {
        return months * SECONDS_PER_MONTH + seconds;
    }

    /**
     * @return the length of this duration in whole minutes
     */
    public long toMinutes() {
        return toSeconds() / 60;
    }

    /**
     * @return the length of this duration in whole hours
     */
    public long toHours() {
        return toSeconds() / 3600;
    }

    /**
     * @return the length of this duration in whole days
     */
    public long toDays() {
        return toSeconds() / 86400;
    }

    /**
     * @return the length of this duration in whole weeks
     */
    public long toWeeks() {
        return toSeconds() / 604800;
    }


    @Override
    public int compareTo(@NotNull final JDuration o) {
        return Long.compare(this.toSeconds(), o.toSeconds());
    }

    @Override
    public @NotNull String janitorClassName() {
        return "duration";
    }

    @Override
    public @NotNull JDuration janitorGetHostValue() {
        return this;
    }

    @Override
    public @NotNull String janitorToString() {
        return toString();
    }

    /**
     * Define truthiness: the duration is not zero.
     * @return true if the duration is not zero
     */
    @Override
    public boolean janitorIsTrue() {
        return toSeconds() != 0;
    }

    @Override
    public String toString() {
        if (!isMixed()) {
            return "@" + amount + unit.tag;
        }
        if (months < 0 && seconds > 0) {
            return "@" + seconds + "s - @" + -months + "mo";
        }
        return "@" + months + (seconds < 0 ? "mo - @" : "mo + @") + Math.abs(seconds) + "s";
    }

    /**
     * Get the amount of the duration. For a duration that has both months and seconds, this is its average length in seconds.
     * @return the amount
     */
    public long getAmount() {
        return amount;
    }

    /**
     * Get the unit of the duration.
     * @return the unit
     */
    public JDurationKind getUnit() {
        return unit;
    }

    /**
     * Two durations are equal if they have the same amount of seconds, regardless of how those were specified.
     * E.g. @1d and @86400s are equal.
     * @param obj the other object
     * @return true if the objects are equal
     */
    @Override
    public boolean equals(final Object obj) {
        return obj instanceof JDuration dur && dur.toSeconds() == toSeconds();
    }

    @Override
    public int hashCode() {
        return Long.hashCode(toSeconds());
    }

    /**
     * Add a duration to a date.
     * Once you add a fraction of a day, the result will be a datetime.
     * @param date the date
     * @param duration the duration
     * @return the new date or datetime
     */
    public static JanitorObject add(final JanitorScriptProcess process, final JDate date, final JDuration duration) {
        if (duration.isMixed()) {
            return process.getBuiltins().dateTime(date.janitorGetHostValue().atStartOfDay().plusMonths(duration.months).plusSeconds(duration.seconds));
        }
        if (duration.getUnit() == null || duration.getAmount() == 0) {
            return date;
        }
        return switch (duration.getUnit()) {
            case YEARS -> process.getBuiltins().date(date.janitorGetHostValue().plusYears(duration.getAmount()));
            case MONTHS -> process.getBuiltins().date(date.janitorGetHostValue().plusMonths(duration.getAmount()));
            case WEEKS -> process.getBuiltins().date(date.janitorGetHostValue().plusWeeks(duration.getAmount()));
            case DAYS -> process.getBuiltins().date(date.janitorGetHostValue().plusDays(duration.getAmount()));
            case HOURS -> process.getBuiltins().dateTime(date.janitorGetHostValue().atStartOfDay().plusHours(duration.getAmount()));
            case MINUTES -> process.getBuiltins().dateTime(date.janitorGetHostValue().atStartOfDay().plusMinutes(duration.getAmount()));
            case SECONDS -> process.getBuiltins().dateTime(date.janitorGetHostValue().atStartOfDay().plusSeconds(duration.getAmount()));
        };
    }

    /**
     * Add a duration to a datetime.
     * @param dateTime the datetime
     * @param duration the duration
     * @return the new datetime
     */
    public static JanitorObject add(final JanitorScriptProcess process, final JDateTime dateTime, final JDuration duration) {
        if (duration.isMixed()) {
            return process.getBuiltins().dateTime(dateTime.janitorGetHostValue().plusMonths(duration.months).plusSeconds(duration.seconds));
        }
        if (duration.getUnit() == null || duration.getAmount() == 0) {
            return dateTime;
        }
        return switch (duration.getUnit()) {
            case YEARS -> process.getBuiltins().dateTime(dateTime.janitorGetHostValue().plusYears(duration.getAmount()));
            case MONTHS -> process.getBuiltins().dateTime(dateTime.janitorGetHostValue().plusMonths(duration.getAmount()));
            case WEEKS -> process.getBuiltins().dateTime(dateTime.janitorGetHostValue().plusWeeks(duration.getAmount()));
            case DAYS -> process.getBuiltins().dateTime(dateTime.janitorGetHostValue().plusDays(duration.getAmount()));
            case HOURS -> process.getBuiltins().dateTime(dateTime.janitorGetHostValue().plusHours(duration.getAmount()));
            case MINUTES -> process.getBuiltins().dateTime(dateTime.janitorGetHostValue().plusMinutes(duration.getAmount()));
            case SECONDS -> process.getBuiltins().dateTime(dateTime.janitorGetHostValue().plusSeconds(duration.getAmount()));
        };
    }


    /**
     * Subtract a duration from a date.
     * Once you subtract a fraction of a day, the result will be a datetime.
     * @param date the date
     * @param duration the duration
     * @return the new date or datetime
     */
    public static JanitorObject subtract(final JanitorScriptProcess process, final JDate date, final JDuration duration) {
        if (duration.isMixed()) {
            return process.getBuiltins().dateTime(date.janitorGetHostValue().atStartOfDay().minusMonths(duration.months).minusSeconds(duration.seconds));
        }
        if (duration.getUnit() == null || duration.getAmount() == 0) {
            return date;
        }
        return switch (duration.getUnit()) {
            case YEARS -> process.getBuiltins().date(date.janitorGetHostValue().minusYears(duration.getAmount()));
            case MONTHS -> process.getBuiltins().date(date.janitorGetHostValue().minusMonths(duration.getAmount()));
            case WEEKS -> process.getBuiltins().date(date.janitorGetHostValue().minusWeeks(duration.getAmount()));
            case DAYS -> process.getBuiltins().date(date.janitorGetHostValue().minusDays(duration.getAmount()));
            case HOURS -> process.getBuiltins().dateTime(date.janitorGetHostValue().atStartOfDay().minusHours(duration.getAmount()));
            case MINUTES -> process.getBuiltins().dateTime(date.janitorGetHostValue().atStartOfDay().minusMinutes(duration.getAmount()));
            case SECONDS -> process.getBuiltins().dateTime(date.janitorGetHostValue().atStartOfDay().minusSeconds(duration.getAmount()));
        };
    }

    /**
     * Adds two durations.
     * @param process the running script process
     * @param left the first duration
     * @param right the second duration
     * @return the sum, in months and seconds
     */
    public static JDuration add(final JanitorScriptProcess process, final JDuration left, final JDuration right) {
        return of(process, left.dispatcher, left.months + right.months, left.seconds + right.seconds);
    }

    /**
     * Subtracts one duration from another.
     * @param process the running script process
     * @param left the duration to subtract from
     * @param right the duration to subtract
     * @return the difference, in months and seconds
     */
    public static JDuration subtract(final JanitorScriptProcess process, final JDuration left, final JDuration right) {
        return of(process, left.dispatcher, left.months - right.months, left.seconds - right.seconds);
    }

    /**
     * Subtract a duration from a datetime.
     * @param dateTime the datetime
     * @param duration the duration
     * @return the new datetime
     */
    public static JanitorObject subtract(final JanitorScriptProcess process, final JDateTime dateTime, final JDuration duration) {
        if (duration.isMixed()) {
            return process.getBuiltins().dateTime(dateTime.janitorGetHostValue().minusMonths(duration.months).minusSeconds(duration.seconds));
        }
        if (duration.getUnit() == null || duration.getAmount() == 0) {
            return dateTime;
        }
        return switch (duration.getUnit()) {
            case YEARS -> process.getBuiltins().dateTime(dateTime.janitorGetHostValue().minusYears(duration.getAmount()));
            case MONTHS -> process.getBuiltins().dateTime(dateTime.janitorGetHostValue().minusMonths(duration.getAmount()));
            case WEEKS -> process.getBuiltins().dateTime(dateTime.janitorGetHostValue().minusWeeks(duration.getAmount()));
            case DAYS -> process.getBuiltins().dateTime(dateTime.janitorGetHostValue().minusDays(duration.getAmount()));
            case HOURS -> process.getBuiltins().dateTime(dateTime.janitorGetHostValue().minusHours(duration.getAmount()));
            case MINUTES -> process.getBuiltins().dateTime(dateTime.janitorGetHostValue().minusMinutes(duration.getAmount()));
            case SECONDS -> process.getBuiltins().dateTime(dateTime.janitorGetHostValue().minusSeconds(duration.getAmount()));
        };
    }


    /**
     * Creates a new duration.
     * @param dispatcher the dispatcher for durations
     * @param amount the amount, in units of the given kind
     * @param unit the kind of unit
     * @return the new duration
     */
    public static JDuration newInstance(final Dispatcher<JDuration> dispatcher, final long amount, final JDurationKind unit) {
        return new JDuration(dispatcher, amount, unit);
    }

    /**
     * Multiplies a duration by a factor.
     * @param process the running script process
     * @param duration the duration
     * @param number the factor
     * @return the scaled duration; a part of a month counts with its average length in seconds
     */
    public static JDuration multiply(JanitorScriptProcess process, JDuration duration, Double number) {
        return scaled(process, duration, duration.months * number, duration.seconds * number, duration.toSeconds() * number);
    }

    /**
     * Divides a duration by a divisor.
     * @param process the running script process
     * @param duration the duration
     * @param number the divisor
     * @return the scaled duration; a part of a month counts with its average length in seconds
     * @throws ArithmeticException if the divisor is zero
     */
    public static JDuration divide(JanitorScriptProcess process, JDuration duration, Double number) {
        if (number == 0) {
            throw new ArithmeticException("/ by zero");
        }
        return scaled(process, duration, duration.months / number, duration.seconds / number, duration.toSeconds() / number);
    }

    private static JDuration scaled(final JanitorScriptProcess process, final JDuration duration, final double months, final double seconds, final double length) {
        if (duration.months == 0 || !(Math.abs(months) <= MAX_MONTHS)) {
            return process.getBuiltins().duration((long) length, JDurationKind.SECONDS);
        }
        // 100 * 0.29 is a little less than 29, but means 29 months
        final long nearest = Math.round(months);
        if (Math.abs(months - nearest) < 1e-9 * Math.max(1, Math.abs(months))) {
            return of(process, duration.dispatcher, nearest, (long) seconds);
        }
        final long wholeMonths = (long) months;
        return of(process, duration.dispatcher, wholeMonths, (long) ((months - wholeMonths) * SECONDS_PER_MONTH + seconds));
    }

    /**
     * Kinds of durations, from second to year.
     */
    public enum JDurationKind {
        // I'm really not a big fan of these Doc comments, BUT I've decided to provide good Javadocs, and without them,
        // we get errors building the Javadoc. So here we are.
        /** Years  */  YEARS("y", ChronoUnit.YEARS),
        /** Months */  MONTHS("mo", ChronoUnit.MONTHS),
        /** Weeks */   WEEKS("w", ChronoUnit.WEEKS),
        /** Days */    DAYS("d", ChronoUnit.DAYS),
        /** Hours */   HOURS("h", ChronoUnit.HOURS),
        /** Minutes */ MINUTES("mi", ChronoUnit.MINUTES),
        /** Seconds */ SECONDS("s", ChronoUnit.SECONDS);

        public final String tag;
        public final TemporalUnit unit;

        /**
         * Create a new JDurationKind.
         * @param tag the tag, script side
         * @param unit the unit, java side
         */
        JDurationKind(final String tag, final TemporalUnit unit) {
            this.tag = tag;
            this.unit = unit;
        }

    }
}
