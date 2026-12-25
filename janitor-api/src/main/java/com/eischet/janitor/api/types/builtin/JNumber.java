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
        // Not every long has a double of the same value, so converting ints would make different numbers equal.
        final boolean leftIsInt = janitorGetHostValue() instanceof Long;
        final boolean rightIsInt = o.janitorGetHostValue() instanceof Long;
        if (leftIsInt && rightIsInt) {
            return Long.compare(toLong(), o.toLong());
        }
        if (leftIsInt) {
            return compareExactly(toLong(), o.toDouble());
        }
        if (rightIsInt) {
            return -compareExactly(o.toLong(), toDouble());
        }
        return compareDoubles(toDouble(), o.toDouble());
    }

    /**
     * The hash code of a number. Equal numbers have the same one, no matter if they are ints or floats.
     * @param number a number
     * @return the hash code
     */
    static int hash(final @NotNull JNumber number) {
        if (number.janitorGetHostValue() instanceof Long) {
            return 31 + Long.hashCode(number.toLong());
        }
        final double value = number.toDouble();
        final long whole = (long) value;
        return (double) whole == value ? 31 + Long.hashCode(whole) : Double.hashCode(value);
    }

    /**
     * Compares an int to a float by their exact values.
     * @param left the int
     * @param right the float
     * @return a negative number, 0 or a positive number if left is less than, equal to or greater than right
     */
    static int compareExactly(final long left, final double right) {
        if (Double.isNaN(right) || right >= 0x1p63) {
            return -1;
        }
        if (right < -0x1p63) {
            return 1;
        }
        final long whole = (long) right;
        return left != whole ? Long.compare(left, whole) : compareDoubles(0.0, right - whole);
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
