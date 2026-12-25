// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.api.types.builtin;

import com.eischet.janitor.api.types.JanitorObject;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * An operation that is going through the elements of a list or map, on the current thread. Coming across the same list or map again while
 * the operation is still inside of it means that it contains itself, and that the operation would never end.
 */
public record Traversal(@NotNull Operation operation, @NotNull JanitorObject container, @Nullable JanitorObject comparedWith, @Nullable Traversal outer) implements AutoCloseable {

    /** What is being done with a list or map. */
    public enum Operation {TEXT, HOST_TEXT, JSON, COMPARE, HASH}

    private static final ThreadLocal<Traversal> RUNNING = new ThreadLocal<>();

    static @NotNull Traversal enter(final @NotNull Operation operation, final @NotNull JanitorObject container) {
        return enter(operation, container, null);
    }

    /**
     * Starts going through a list or map. Call {@link #close()} at the end.
     * @param operation what is being done
     * @param container the list or map
     * @param comparedWith the other list or map of a comparison
     * @return the traversal
     * @throws SelfReferenceException if the same operation is already inside of this list or map
     */
    static @NotNull Traversal enter(final @NotNull Operation operation, final @NotNull JanitorObject container, final @Nullable JanitorObject comparedWith) {
        final Traversal outer = RUNNING.get();
        for (Traversal running = outer; running != null; running = running.outer) {
            if (running.operation == operation && running.container == container && running.comparedWith == comparedWith) {
                throw new SelfReferenceException("the " + container.janitorClassName() + " contains itself");
            }
        }
        final Traversal traversal = new Traversal(operation, container, comparedWith, outer);
        RUNNING.set(traversal);
        return traversal;
    }

    /**
     * Forgets everything that is running on this thread. For the interpreter, after a stack overflow, which can also prevent
     * {@link #close()} from doing its work.
     */
    public static void reset() {
        RUNNING.remove();
    }

    @Override
    public void close() {
        if (outer == null) {
            RUNNING.remove();
        } else {
            RUNNING.set(outer);
        }
    }
}
