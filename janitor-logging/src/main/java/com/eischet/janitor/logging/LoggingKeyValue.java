// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.logging;

import java.util.Objects;

/**
 * A key-value pair that is attached to a log message.
 */
public class LoggingKeyValue {
    private final String key;
    private final Object value;

    /**
     * @param key the key
     * @param value the value
     */
    public LoggingKeyValue(final String key, final Object value) {
        this.key = key;
        this.value = value;
    }

    /**
     * @return the key
     */
    public String getKey() {
        return key;
    }

    /**
     * @return the value
     */
    public Object getValue() {
        return value;
    }

    @Override
    public boolean equals(final Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof LoggingKeyValue that)) {
            return false;
        }
        return Objects.equals(key, that.key) && Objects.equals(value, that.value);
    }

    @Override
    public int hashCode() {
        return Objects.hash(key, value);
    }

    @Override
    public String toString() {
        return "LoggingKeyValue[key=" + key + ", value=" + value + "]";
    }
}
