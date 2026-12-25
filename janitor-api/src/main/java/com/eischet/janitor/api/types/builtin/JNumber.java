// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.api.types.builtin;

import org.jetbrains.annotations.NotNull;

import com.eischet.janitor.api.types.JConstant;
import com.eischet.janitor.toolbox.json.api.JsonExportablePrimitive;

import java.math.BigDecimal;

/** Common interface of the numeric types, i.e. integers and floats. */
public interface JNumber extends JConstant, JsonExportablePrimitive, Comparable<JNumber> {

    /**
     * Return the inner/host value of this JNumber.
     * This override is here to constrain subclasses to Number subclasses, enabling
     * users to safely expect Number.
     * @return the numeric value
     */
    @Override
    @NotNull
    Number janitorGetHostValue();

    /**
     * Retrieve the double value or convert this value to a double.
     * @return the inner/host value, as a double
     */
    double toDouble();

    /**
     * Retrieve the long value or convert this value to a long.
     * @return the inner/host value, as a long
     */
    long toLong();

    /**
     * @return the number as a BigDecimal
     */
    BigDecimal toBigDecimal();

    @Override
    default int compareTo(@NotNull JNumber o) {
        // Comparing via double loses precision for long values beyond 2^53, so two distinct
        // JInt values could wrongly compare as equal. Compare as longs when both sides are
        // integral; mixed int/float comparisons still go through double, which is unavoidable
        // since a double can't exactly represent every long anyway.
        if (janitorGetHostValue() instanceof Long left && o.janitorGetHostValue() instanceof Long right) {
            return Long.compare(left, right);
        }
        return compareDoubles(toDouble(), o.toDouble());
    }

    /**
     * The hash code of a number. Equal numbers have the same one, no matter if they are ints or floats.
     * @param number a number
     * @return the hash code
     */
    static int hash(final @NotNull JNumber number) {
        // an int equals the float that it is rounded to, so large ints need to be rounded here, too
        final double value = number.toDouble();
        final long whole = (long) value;
        return (double) whole == value ? 31 + Long.hashCode(whole) : Double.hashCode(value);
    }

    /**
     * Compares floating point numbers like the language does: 0.0 and -0.0 are equal, NaN equals itself and is greater than all others.
     * @param left a number
     * @param right another number
     * @return a negative number, 0 or a positive number if left is less than, equal to or greater than right
     */
    static int compareDoubles(final double left, final double right) {
        // adding 0.0 turns -0.0 into 0.0 and changes nothing else
        return Double.compare(left + 0.0, right + 0.0);
    }
}
