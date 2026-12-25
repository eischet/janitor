// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.api.types.builtin;

import com.eischet.janitor.api.types.JanitorObject;
import org.jetbrains.annotations.NotNull;

import java.util.ConcurrentModificationException;
import java.util.Iterator;
import java.util.function.IntSupplier;

/**
 * Iterates over the entries of a map or set, and fails at its next step once any were added or removed in the meantime. Java's own
 * iterators do not notice this after the last entry, and end instead.
 */
class ChangeCheckingIterator implements Iterator<JanitorObject> {

    private final @NotNull Iterator<JanitorObject> elements;
    private final @NotNull IntSupplier changes;
    private final @NotNull String message;
    private final int expectedChanges;

    /**
     * Create a new iterator.
     * @param elements the iterator to check
     * @param changes counts the changes that add or remove entries
     * @param message the error message
     */
    ChangeCheckingIterator(final @NotNull Iterator<JanitorObject> elements, final @NotNull IntSupplier changes, final @NotNull String message) {
        this.elements = elements;
        this.changes = changes;
        this.message = message;
        this.expectedChanges = changes.getAsInt();
    }

    private void check() {
        if (changes.getAsInt() != expectedChanges) {
            throw new ConcurrentModificationException(message);
        }
    }

    @Override
    public boolean hasNext() {
        check();
        return elements.hasNext();
    }

    @Override
    public JanitorObject next() {
        check();
        return elements.next();
    }

    @Override
    public void remove() {
        check();
        elements.remove();
    }
}
