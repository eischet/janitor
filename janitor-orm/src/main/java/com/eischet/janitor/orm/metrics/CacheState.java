// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.orm.metrics;

import org.jetbrains.annotations.Nullable;

import java.time.Duration;
import java.util.Objects;

/**
 * The state of a DAO's entity cache, for monitoring.
 */
public class CacheState {
    private final int size;
    private final int maxSize;
    private final @Nullable Duration ttl;

    /**
     * @param size the number of entries now; -1 if the cache cannot tell
     * @param maxSize the maximum number of entries; -1 if there is none or the cache cannot tell
     * @param ttl how long an entry stays valid; null if entries do not expire or the cache cannot tell
     */
    public CacheState(final int size, final int maxSize, final @Nullable Duration ttl) {
        this.size = size;
        this.maxSize = maxSize;
        this.ttl = ttl;
    }

    /**
     * @return the number of entries now; -1 if the cache cannot tell
     */
    public int getSize() {
        return size;
    }

    /**
     * @return the maximum number of entries; -1 if there is none or the cache cannot tell
     */
    public int getMaxSize() {
        return maxSize;
    }

    /**
     * @return how long an entry stays valid; null if entries do not expire or the cache cannot tell
     */
    public @Nullable Duration getTtl() {
        return ttl;
    }

    @Override
    public boolean equals(final Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof CacheState that)) {
            return false;
        }
        return size == that.size && maxSize == that.maxSize && Objects.equals(ttl, that.ttl);
    }

    @Override
    public int hashCode() {
        return Objects.hash(size, maxSize, ttl);
    }

    @Override
    public String toString() {
        return "CacheState[size=" + size + ", maxSize=" + maxSize + ", ttl=" + ttl + "]";
    }
}
