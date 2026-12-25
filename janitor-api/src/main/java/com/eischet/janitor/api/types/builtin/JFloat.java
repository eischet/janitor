// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.api.types.builtin;

import com.eischet.janitor.api.types.dispatch.Dispatcher;
import com.eischet.janitor.api.types.wrapped.JanitorWrapper;
import com.eischet.janitor.toolbox.json.api.JsonException;
import com.eischet.janitor.toolbox.json.api.JsonOutputStream;
import org.jetbrains.annotations.NotNull;

import java.math.BigDecimal;

/**
 * A float object, representing a floating-point number.
 */
public class JFloat extends JanitorWrapper<Double> implements JNumber {

    private JFloat(final Dispatcher<JanitorWrapper<Double>> dispatcher, final Double wrapped) {
        super(dispatcher, wrapped);
    }

    @Override
    public @NotNull Double janitorGetHostValue() {
        return wrapped;
    }

    @Override
    public String toString() {
        return String.valueOf(wrapped);
    }

    /**
     * Numbers are equal if {@code ==} says so in scripts, no matter if they are ints or floats.
     * @param object the other object
     * @return true if it is an equal number
     */
    @Override
    public boolean equals(final Object object) {
        return object instanceof JNumber other && compareTo(other) == 0;
    }

    @Override
    public int hashCode() {
        return JNumber.hash(this);
    }

    @Override
    public boolean janitorIsTrue() {
        return wrapped != 0.0;
    }

    /**
     * Get the value of the number.
     * It does not matter what you initially put into this, you'll always get back a double.
     * @return the value
     */
    public double getValue() {
        return wrapped;
    }

    /**
     * Get the value of the number as a double.
     * @return the value
     * TODO: this is kind of redundant, and should be removed
     */
    @Override
    public double toDouble() {
        return wrapped;
    }

    @Override
    public long toLong() {
        return wrapped.longValue();
    }

    @Override
    public BigDecimal toBigDecimal() {
        return BigDecimal.valueOf(wrapped);
    }


    @Override
    public @NotNull String janitorClassName() {
        return "float";
    }

    @Override
    public boolean isDefaultOrEmpty() {
        return wrapped == 0.0d;
    }

    @Override
    public void writeJson(final JsonOutputStream producer) throws JsonException {
        producer.value(wrapped);
    }

    /**
     * Creates a new float value.
     * @param dispatcher the dispatcher for floats
     * @param value the number to wrap
     * @return the new value
     */
    public static JFloat newInstance(final Dispatcher<JanitorWrapper<Double>> dispatcher, final double value) {
        return new JFloat(dispatcher, value);
    }

}
