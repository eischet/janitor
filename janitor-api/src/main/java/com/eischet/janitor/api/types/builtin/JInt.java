// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.api.types.builtin;

import com.eischet.janitor.api.JanitorScriptProcess;
import com.eischet.janitor.api.errors.runtime.JanitorRuntimeException;
import com.eischet.janitor.api.types.JanitorObject;
import com.eischet.janitor.api.types.dispatch.Dispatcher;
import com.eischet.janitor.api.types.wrapped.JanitorWrapper;
import com.eischet.janitor.toolbox.json.api.JsonException;
import com.eischet.janitor.toolbox.json.api.JsonOutputStream;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;

/**
 * An integer object, representing a 64-bit signed integer.
 * This is one of the built-in types that Janitor provides automatically.
 */
public class JInt extends JanitorWrapper<Long> implements JNumber {

    public JInt(final Dispatcher<JanitorWrapper<Long>> dispatcher, final Long wrapped) {
        super(dispatcher, wrapped);
    }

    @Override
    public @Nullable JanitorObject janitorGetAttribute(final @NotNull JanitorScriptProcess process, final @NotNull String name, final boolean required) throws JanitorRuntimeException {
        if ("epoch".equals(name)) {
            // a property of the dispatch table does not see the process, whose time zone counts here
            return process.getBuiltins().dateTime(LocalDateTime.ofInstant(Instant.ofEpochSecond(janitorGetHostValue()), process.getZoneId()));
        }
        return super.janitorGetAttribute(process, name, required);
    }



    /**
     * Defined truthiness: value is not zero.
     *
     * @return true if the value is not zero
     */
    @Override
    public boolean janitorIsTrue() {
        return wrapped != 0;
    }

    @Override
    public @NotNull Long janitorGetHostValue() {
        return wrapped;
    }

    /**
     * Get the integer as a double.
     *
     * @return the integer as a double
     */
    public double getAsDouble() {
        return wrapped.doubleValue();
    }

    /**
     * Get the integer as an int.
     * Beware: long values overflowing int values will be crippled
     *
     * @return the integer as an int
     */
    public int getAsInt() {
        return wrapped.intValue();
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

    /**
     * Get the value of the integer.
     *
     * @return the integer
     */
    public long getValue() {
        return wrapped;
    }



    @Override
    public @NotNull String janitorClassName() {
        return "int";
    }

    @Override
    public boolean isDefaultOrEmpty() {
        return wrapped == 0;
    }

    @Override
    public void writeJson(final JsonOutputStream producer) throws JsonException {
        producer.value(wrapped);
    }

    /**
     * Creates a new integer value.
     * @param dispatcher the dispatcher for integers
     * @param value the number to wrap
     * @return the new value
     */
    public static JInt newInstance(final Dispatcher<JanitorWrapper<Long>> dispatcher, final long value) {
        return new JInt(dispatcher, value);
    }

    @Override
    public double toDouble() {
        return (double) wrapped;
    }

    @Override
    public long toLong() {
        return wrapped;
    }

    @Override
    public BigDecimal toBigDecimal() {
        return BigDecimal.valueOf(wrapped);
    }

}
