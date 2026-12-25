// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.api.types.builtin;

import com.eischet.janitor.api.types.dispatch.Dispatcher;
import com.eischet.janitor.api.types.wrapped.JanitorWrapper;
import com.eischet.janitor.api.types.JIterable;
import com.eischet.janitor.api.types.JanitorObject;
import com.eischet.janitor.toolbox.json.api.JsonException;
import com.eischet.janitor.toolbox.json.api.JsonExportable;
import com.eischet.janitor.toolbox.json.api.JsonExportableList;
import com.eischet.janitor.toolbox.json.api.JsonOutputStream;
import com.eischet.janitor.toolbox.json.api.JsonWriter;
import org.jetbrains.annotations.NotNull;

import java.util.HashSet;
import java.util.Iterator;
import java.util.Set;
import java.util.StringJoiner;

/**
 * A set object, representing a mutable set of Janitor objects.
 * This is one of the built-in types that Janitor provides automatically.
 * There's currently no syntax to define a set directly, though.
 */
public class JSet extends JanitorWrapper<Set<JanitorObject>> implements JIterable, JsonExportableList {

    /** Counts the changes that add or remove elements, so that a loop over the set notices them. */
    private int changes;

    private JSet(final Dispatcher<JanitorWrapper<Set<JanitorObject>>> dispatcher, final Set<JanitorObject> set) {
        super(dispatcher, set);
    }


    @Override
    public @NotNull Set<JanitorObject> janitorGetHostValue() {
        return wrapped;
    }

    @Override
    public @NotNull String janitorToString() {
        final StringJoiner joiner = new StringJoiner(", ", "[", "]");
        try (Traversal ignored = Traversal.enter(Traversal.Operation.TEXT, this)) {
            for (final JanitorObject element : wrapped) {
                joiner.add(element == null ? "null" : element.janitorToString());
            }
        }
        return joiner.toString();
    }

    @Override
    public boolean janitorIsTrue() {
        return !wrapped.isEmpty();
    }

    /**
     * Iterates over the elements. Adding or removing elements in the meantime makes the iterator fail at its next step.
     * @return the iterator
     */
    @Override
    public Iterator<JanitorObject> getIterator() {
        return new ChangeCheckingIterator(wrapped.iterator(), () -> changes, "the set was changed while a loop was running over it; loop over a copy instead, e.g. set.toList()");
    }

    /**
     * Get the size of the set.
     * @return the size
     */
    public int size() {
        return wrapped.size();
    }

    /**
     * Add an element to the set.
     * @param value the value
     * @return true if the set did not already contain the element
     * @throws SelfReferenceException if the element is this set itself
     * @see HashSet#add(Object)
     */
    public boolean add(JanitorObject value) {
        SelfReferenceException.reject(this, value);
        return changed(wrapped.add(value));
    }

    /**
     * Remove an element from the set.
     * @param value the value
     * @return true if the set contained the element
     * @see HashSet#remove(Object)
     */
    public boolean remove(JanitorObject value) {
        return changed(wrapped.remove(value));
    }

    private boolean changed(final boolean changed) {
        if (changed) {
            ++changes;
        }
        return changed;
    }

    /**
     * Check if the set contains an element.
     * @param value the value
     * @return true if the set contains the element
     * @see HashSet#contains(Object)
     */
    public boolean contains(JanitorObject value) {
        return wrapped.contains(value);
    }

    /**
     * Two sets are equal if they have equal elements.
     * @param object the other object
     * @return true if it is a set with equal elements
     * @throws SelfReferenceException if the sets contain themselves, unless another difference is found first
     */
    @Override
    public boolean equals(final Object object) {
        if (this == object) {
            return true;
        }
        if (!(object instanceof JSet other) || wrapped.size() != other.wrapped.size()) {
            return false;
        }
        try (Traversal ignored = Traversal.enter(Traversal.Operation.COMPARE, this, other)) {
            return super.equals(other);
        }
    }

    @Override
    public int hashCode() {
        try (Traversal ignored = Traversal.enter(Traversal.Operation.HASH, this)) {
            return super.hashCode();
        }
    }

    /** The text of this set for logs and error messages of the host. This never fails, not even if the set contains itself. */
    @Override
    public String toString() {
        try (Traversal ignored = Traversal.enter(Traversal.Operation.HOST_TEXT, this)) {
            return wrapped.toString();
        } catch (SelfReferenceException e) {
            return "[...]";
        }
    }

    @Override
    public boolean isDefaultOrEmpty() {
        return wrapped.isEmpty();
    }

    /** Writes the elements as a JSON array, in no particular order. */
    @Override
    public void writeJson(final JsonOutputStream producer) throws JsonException {
        try (Traversal ignored = Traversal.enter(Traversal.Operation.JSON, this)) {
            writeElements(producer);
        } catch (SelfReferenceException e) {
            throw new JsonException("cannot write json: " + e.getMessage(), e);
        }
    }

    private void writeElements(final JsonOutputStream producer) throws JsonException {
        producer.beginArray();
        for (final JanitorObject element : wrapped) {
            if (element instanceof JsonExportable exportable) {
                exportable.writeJson(producer);
            } else if (element instanceof JsonWriter writer) {
                writer.writeJson(producer);
            } else {
                throw new JsonException("cannot write " + element + " as json because it does not implement JsonExportable or JsonWriter");
            }
        }
        producer.endArray();
    }

    @Override
    public @NotNull String janitorClassName() {
        return "set";
    }


    /**
     * Creates a new set value.
     * @param dispatcher the dispatcher for sets
     * @param set the set to wrap
     * @return the new value
     */
    public static JSet newInstance(final Dispatcher<JanitorWrapper<Set<JanitorObject>>> dispatcher, final Set<JanitorObject> set) {
        return new JSet(dispatcher, set);
    }

}