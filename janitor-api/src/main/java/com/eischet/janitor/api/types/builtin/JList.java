// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.api.types.builtin;

import com.eischet.janitor.api.Janitor;
import com.eischet.janitor.api.JanitorEnvironment;
import com.eischet.janitor.api.types.JIterable;
import com.eischet.janitor.api.types.JanitorObject;
import com.eischet.janitor.api.types.TemporaryAssignable;
import com.eischet.janitor.api.types.composed.JanitorComposed;
import com.eischet.janitor.api.types.dispatch.DispatchTable;
import com.eischet.janitor.api.types.dispatch.Dispatcher;
import com.eischet.janitor.toolbox.json.api.*;
import org.intellij.lang.annotations.Language;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Unmodifiable;

import java.util.ArrayList;
import java.util.ConcurrentModificationException;
import java.util.Iterator;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.StringJoiner;
import java.util.function.Consumer;
import java.util.stream.Stream;

/**
 * A list object, representing a mutable list of Janitor objects.
 * This is one of the built-in types that Janitor provides automatically.
 */
public class JList extends JanitorComposed<JList> implements JIterable, Iterable<JanitorObject>, JsonExportableList {

    private final List<JanitorObject> list;
    private List<Consumer<JList>> updateReceivers;
    private DispatchTable<?> elementDispatchTable;
    /** Counts the changes that add, remove or reorder elements, so that a loop over the list notices them. */
    private int changes;

    private JList(final Dispatcher<JList> dispatcher, final List<JanitorObject> list) {
        super(dispatcher);
        this.list = list;
    }

    /**
     * Convert a Python-like index into an actual list index.
     * E.g. -1 points to the last element.
     *
     * @param index the index
     * @param len   the length of the list
     * @return the actual "physical" index
     */
    public static int toIndex(final int index, final int len) {
        if (index >= 0) {
            return index;
        } else {
            return len + index; // Pythonic: -1 is the last element, etc.; +i because i is negative :o)
        }
    }

    /**
     * Create a new instance and <b>take ownership of the list passed to us.</b>
     *
     * @param listDispatcher method dispatcher
     * @param objects        initial list
     * @return this
     */
    public static JList newInstance(final DispatchTable<JList> listDispatcher, final List<JanitorObject> objects) {
        return new JList(listDispatcher, objects);
    }

    private static int clamp(final int value, final int min, final int max) {
        return Math.max(min, Math.min(value, max));
    }

    private static List<JanitorObject> toReplacementList(final JanitorObject replacementValue) {
        final JanitorObject unpacked = replacementValue.janitorUnpack();
        if (unpacked instanceof Iterable<?> iterable) {
            final List<JanitorObject> result = new ArrayList<>();
            for (final Object element : iterable) {
                result.add((JanitorObject) element);
            }
            return result;
        }
        throw new IllegalArgumentException("cannot assign " + replacementValue + " to a list slice: not iterable");
    }

    /**
     * Sets the dispatch table that describes the elements of this list, and returns this list for chaining.
     * @param elementDispatchTable the dispatch table for the elements
     * @return this list
     */
    public JList withElementDispatchTable(final DispatchTable<?> elementDispatchTable) {
        setElementDispatchTable(elementDispatchTable);
        return this;
    }

    /**
     * @return the dispatch table that describes the elements of this list, if any
     */
    public DispatchTable<?> getElementDispatchTable() {
        return elementDispatchTable;
    }

    /**
     * Sets the dispatch table that describes the elements of this list.
     * @param elementDispatchTable the dispatch table for the elements
     */
    public void setElementDispatchTable(final DispatchTable<?> elementDispatchTable) {
        this.elementDispatchTable = elementDispatchTable;
    }

    /**
     * Registers a receiver that is notified when the list is changed.
     * @param onUpdate the receiver
     * @return this list
     */
    public @NotNull JList onUpdate(final @NotNull Consumer<JList> onUpdate) {
        if (updateReceivers == null) {
            updateReceivers = new LinkedList<>();
        }
        updateReceivers.add(onUpdate);
        return this;
    }

    /**
     * @return the number of update receivers that are registered with this list
     */
    public int countOnUpdateReceivers() {
        return updateReceivers == null ? 0 : updateReceivers.size();
    }

    private void notifyUpdateReceivers() {
        if (updateReceivers != null && !updateReceivers.isEmpty()) {
            for (final Consumer<JList> updateReceiver : updateReceivers) {
                updateReceiver.accept(this);
            }
        }
    }

    /**
     * Get the size of the list.
     *
     * @return the size
     */
    public int size() {
        return list.size();
    }

    /**
     * Get the element at the given (physical) index.
     *
     * @param index the index
     * @return the element
     */
    public JanitorObject get(int index) {
        return list.get(index);
    }

    /**
     * Resolve a Python-like index (may be negative) to a "physical" index that must already exist in
     * the list, or throw -- the shared bounds-check behind {@link #get(JInt)}, {@link #getIndexed},
     * and {@link #put}: reading or replacing a single slot never grows the list and never clamps, it
     * must reference an existing element, exactly like real Python.
     *
     * @param index the (possibly negative) index
     * @return the resolved, in-range physical index
     */
    private int resolveExistingIndex(final JInt index) {
        final int len = list.size();
        final int resolved = toIndex(index.getAsInt(), len);
        if (resolved < 0 || resolved >= len) {
            throw new IndexOutOfBoundsException("list index " + index.getAsInt() + " out of range for list of size " + len);
        }
        return resolved;
    }

    /**
     * Get the element at the given (physical or "pythonical") index.
     *
     * @param index the index
     * @return the element
     */
    public JanitorObject get(JInt index) {
        return list.get(resolveExistingIndex(index));
    }

    /**
     * Get the element at the given (physical or "pythonical") index.
     * This is not meant for client code, but for internal use in the interpreter.
     * Useful Quirk: this index can be assigned to, e.g. "foo[3] = 'bar'".
     * <p>
     * Unlike range/slice assignment (see {@link #getAssignableRange}), single-index assignment never
     * grows the list, exactly like real Python: the index must already exist, or this throws.
     *
     * @param index the index
     * @return the element
     */
    public JanitorObject getIndexed(JInt index) {
        return TemporaryAssignable.of(
                "[" + index.janitorToString() + "]",
                get(index),
                value -> {
                    list.set(resolveExistingIndex(index), value);
                    notifyUpdateReceivers();
                }
        );
    }

    /**
     * Get a range of elements, Python-style: out-of-range bounds are silently clamped into
     * {@code [0, size()]}, and a descending range (the resolved end at or before the resolved
     * start) reads as empty -- e.g. {@code [1,2,3][1:100] == [1,2,3][1:]} and {@code [1,2,3][2:1] == []}.
     * This is deliberately forgiving, unlike {@link #setRange} -- see JListPythonIndexingTestCase/
     * JListTestCase for the rationale behind why slice *assignment* is stricter than reading.
     *
     * @param start the start index
     * @param end   the end index
     * @return the range, as a fresh, independent list (never a view of this list)
     */
    public JanitorObject getRange(JInt start, JInt end) {
        final int len = list.size();
        final int startIndex = clamp(toIndex(start.getAsInt(), len), 0, len);
        final int endIndex = clamp(toIndex(end.getAsInt(), len), 0, len);
        if (endIndex <= startIndex) {
            return new JList(dispatcher, new ArrayList<>());
        }
        // Must copy here: List.subList() returns a live view backed by the source list, not a
        // snapshot. Without the copy, mutating the returned "slice" (add/remove/set) would mutate
        // the source list too.
        return new JList(dispatcher, new ArrayList<>(list.subList(startIndex, endIndex)));
    }

    /**
     * Get an assignable range of elements: reading it behaves exactly like {@link #getRange}, but it
     * can also be assigned to (e.g. {@code list[1:3] = [10, 20, 30]}), which replaces the selected
     * elements with the assigned collection, growing or shrinking this list as needed -- see
     * {@link #setRange} for the exact (stricter than read) rules for the bounds.
     *
     * @param start the start index
     * @param end   the end index
     * @return an assignable view of the range
     */
    public JanitorObject getAssignableRange(final JInt start, final JInt end) {
        return TemporaryAssignable.of(
                "[" + start.janitorToString() + ":" + end.janitorToString() + "]",
                getRange(start, end),
                replacement -> setRange(start, end, replacement)
        );
    }

    /**
     * Get a range of elements with a step, Python-style (e.g. {@code list[::-1]} for a reversed
     * copy, or {@code list[1:8:2]}). Bounds are clamped exactly like {@link #getRange}; a positive
     * step iterates forward defaulting to the whole list ({@code 0} to {@code size()}) when a bound
     * is omitted, a negative step iterates backward defaulting to the whole list in reverse
     * ({@code size()-1} down to, but not including, {@code -1}) when a bound is omitted -- this is
     * exactly what makes {@code list[::-1]} mean "the whole list, reversed".
     *
     * @param start the start index, or null if omitted ("list[:...]")
     * @param end   the end index, or null if omitted ("list[...:]")
     * @param step  the step, must not be 0
     * @return the resulting range, as a fresh, independent list
     */
    public JanitorObject getSteppedRange(final Integer start, final Integer end, final int step) {
        if (step == 0) {
            throw new IllegalArgumentException("slice step cannot be zero");
        }
        final int len = list.size();
        final int startIndex;
        final int endIndex;
        if (step > 0) {
            startIndex = start == null ? 0 : clamp(toIndex(start, len), 0, len);
            endIndex = end == null ? len : clamp(toIndex(end, len), 0, len);
        } else {
            startIndex = start == null ? len - 1 : clamp(toIndex(start, len), -1, len - 1);
            endIndex = end == null ? -1 : clamp(toIndex(end, len), -1, len - 1);
        }
        final List<JanitorObject> result = new ArrayList<>();
        if (step > 0) {
            for (int i = startIndex; i < endIndex; i += step) {
                result.add(list.get(i));
            }
        } else {
            for (int i = startIndex; i > endIndex; i += step) {
                result.add(list.get(i));
            }
        }
        return new JList(dispatcher, result);
    }

    /**
     * Replace the elements in the range {@code [start, end)} with the elements of
     * {@code replacementValue} (any iterable, typically a list), growing or shrinking this list as
     * needed to accommodate a replacement of a different size than the selected range -- e.g.
     * {@code list[1:3] = [10, 20, 30, 40]} replaces 2 elements with 4, growing the list by 2.
     * <p>
     * Unlike {@link #getRange}, the bounds here are validated strictly, not clamped: after resolving
     * negative indices, both {@code start} and {@code end} must fall into {@code [0, size()]} (that
     * upper bound is a valid, meaningful position: right after the last element, i.e. a pure
     * append), or this throws -- deliberately deviating from real Python (which clamps here too),
     * so that a typo like {@code list[1:1000] = [...]} fails loudly instead of silently succeeding
     * in a probably-unintended way.
     * <p>
     * If the resolved start is greater than the resolved end (e.g. {@code list[3:1] = [...]}), this
     * follows real Python: the selection is empty, and the replacement is inserted at {@code start}
     * without removing anything.
     *
     * @param start            the start index
     * @param end              the end index
     * @param replacementValue the replacement elements (must be iterable)
     */
    public void setRange(final JInt start, final JInt end, final JanitorObject replacementValue) {
        final int len = list.size();
        final int startIndex = toIndex(start.getAsInt(), len);
        final int endIndex = toIndex(end.getAsInt(), len);
        if (startIndex < 0 || startIndex > len) {
            throw new IndexOutOfBoundsException("slice assignment start index " + start.getAsInt() + " out of range for list of size " + len);
        }
        if (endIndex < 0 || endIndex > len) {
            throw new IndexOutOfBoundsException("slice assignment end index " + end.getAsInt() + " out of range for list of size " + len);
        }
        final List<JanitorObject> replacement = toReplacementList(replacementValue);
        final int removeEnd = Math.max(startIndex, endIndex);
        ++changes;
        list.subList(startIndex, removeEnd).clear();
        list.addAll(startIndex, replacement);
        notifyUpdateReceivers();
    }

    /**
     * Insert an element into the list at the given (physical or "pythonical", possibly negative)
     * index, shifting the following elements up by one -- like Python's {@code list.insert(i, x)}.
     * Unlike {@link #getIndexed}/{@link #put} (which replace an existing slot and must reference one
     * that already exists), this never removes anything and is forgiving about out-of-range indices,
     * exactly like Python's {@code insert()}: they're silently clamped into {@code [0, size()]}
     * rather than raising (e.g. inserting at an index far beyond the end just appends).
     *
     * @param index the index to insert at
     * @param value the value
     */
    public void add(JInt index, JanitorObject value) {
        final int len = list.size();
        final int resolved = clamp(toIndex(index.getAsInt(), len), 0, len);
        ++changes;
        list.add(resolved, value);
        notifyUpdateReceivers();
    }

    /**
     * Add an element to the list.
     *
     * @param value the value
     */
    public void add(JanitorObject value) {
        ++changes;
        list.add(value.janitorUnpack());
        notifyUpdateReceivers();
    }

    /**
     * Remove an element from the list.
     *
     * @param value the value
     */
    public void remove(JanitorObject value) {
        final JanitorObject removing = value.janitorUnpack();
        final List<JanitorObject> remaining = stream().filter(e -> !Janitor.Semantics.areEquals(e, removing).janitorIsTrue()).toList();
        if (remaining.size() == list.size()) {
            notifyUpdateReceivers();
        } else {
            replaceAllElements(remaining);
        }
    }

    /**
     * Replace the element at the given (physical or "pythonical", possibly negative) index. Must
     * reference an existing element, exactly like {@link #getIndexed} (which backs {@code list[i] = x}
     * script syntax) -- this is the explicit-method-call equivalent of that, and now shares its
     * bounds-check, so the two can no longer behave differently for the same index.
     *
     * @param index the index
     * @param value the value
     */
    public void put(JInt index, JanitorObject value) {
        list.set(resolveExistingIndex(index), value);
        notifyUpdateReceivers();
    }

    /**
     * Remove all elements from the list.
     */
    @Contract(mutates = "this")
    public void clear() {
        ++changes;
        list.clear();
    }

    /**
     * Replaces the contents of this list, and notifies the update receivers once.
     * @param withTheseElements the new elements
     */
    public void replaceAllElements(final List<JanitorObject> withTheseElements) {
        ++changes;
        list.clear();
        list.addAll(withTheseElements);
        notifyUpdateReceivers();
    }


    @Override
    public @Unmodifiable @NotNull List<JanitorObject> janitorGetHostValue() {
        return List.copyOf(list);
    }

    /**
     * Define truthiness: list is not empty.
     *
     * @return true if the list is not empty
     */
    @Override
    public boolean janitorIsTrue() {
        return !list.isEmpty();
    }

    /**
     * Iterates over the elements. Adding, removing or reordering elements in the meantime, except with the iterator itself, makes the
     * iterator fail at its next step. The iterators of Java's own lists do not notice some of these changes and skip elements instead.
     *
     * @return an iterator that throws a {@link ConcurrentModificationException} after such a change
     */
    @Override
    public Iterator<JanitorObject> getIterator() {
        return new ElementIterator();
    }

    private class ElementIterator implements Iterator<JanitorObject> {

        private final Iterator<JanitorObject> elements = list.iterator();
        private int expectedChanges = changes;

        private void check() {
            if (changes != expectedChanges) {
                throw new ConcurrentModificationException("the list was changed while a loop was running over it; loop over a copy instead, e.g. list.toList()");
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
            expectedChanges = ++changes;
        }
    }

    /**
     * Get a stream of the elements.
     *
     * @return the stream
     */
    public Stream<JanitorObject> stream() {
        return list.stream();
    }

    /**
     * Remote and return the first element of the list, like a stack where #0 is at the top, or like a queue.
     *
     * @return the first element, or NULL if the list was empty
     */
    public JanitorObject popFirst() {
        if (list.isEmpty()) {
            return JNull.NULL;
        } else {
            ++changes;
            final JanitorObject removed = list.remove(0);
            notifyUpdateReceivers();
            return removed;
        }
    }

    /**
     * Set an element in the list.
     * If the list is too small to accommodate the element, it will be grown by adding NULL objects as required.
     *
     * @param index the index
     * @param value the value
     */
    public void set(JInt index, JanitorObject value) {
        final int jindex = index.janitorGetHostValue().intValue();
        while (list.size() <= jindex) {
            ++changes;
            list.add(Janitor.NULL);
        }
        list.set(jindex, value);
    }

    @NotNull
    @Override
    public Iterator<JanitorObject> iterator() {
        return getIterator();
    }

    @Override
    public @NotNull String janitorClassName() {
        return "list";
    }

    /**
     * Check if the list is empty.
     *
     * @return true if the list is empty
     */
    public boolean isEmpty() {
        return list.isEmpty();
    }

    @Override
    public boolean isDefaultOrEmpty() {
        return isEmpty();
    }

    /**
     * Reads the elements of a JSON array from the stream, appending them to this list, using the current environment.
     *
     * @param stream the JSON stream, positioned at the start of an array
     * @throws JsonException if the JSON is malformed, e.g. it's not an array
     * @see #readJson(JanitorEnvironment, JsonInputStream)
     */
    @Override
    public void readJson(final JsonInputStream stream) throws JsonException {
        readJson(Janitor.current(), stream);
    }

    /**
     * Reads the elements of a JSON array from the stream, appending them to this list.
     * If the list has an {@link #getElementDispatchTable() element dispatch table}, that table reads each element;
     * otherwise elements are created by the given environment, using {@link Janitor#readJsonValue(JanitorEnvironment, JsonInputStream)}.
     *
     * @param environment the environment that creates the elements, e.g. the one of the running script
     * @param stream the JSON stream, positioned at the start of an array
     * @throws JsonException if the JSON is malformed, e.g. it's not an array
     */
    public void readJson(final @NotNull JanitorEnvironment environment, final JsonInputStream stream) throws JsonException {
        stream.beginArray();
        while (stream.hasNext()) {
            if (elementDispatchTable != null) {
                elementDispatchTable.readAsListElement(stream, this::add);
            } else {
                add(Janitor.readJsonValue(environment, stream));
            }
        }
        stream.endArray();
    }

    @Override
    public void writeJson(final JsonOutputStream producer) throws JsonException {
        producer.beginArray();
        for (final JanitorObject jObj : list) {
            if (jObj instanceof JsonExportable ex) {
                ex.writeJson(producer);
            } else if (jObj instanceof JsonWriter jw) {
                jw.writeJson(producer);
            } else {
                throw new JsonException("cannot write " + jObj + " as json because it does not implement JsonExportable or JsonWriter");
            }
        }
        producer.endArray();
    }

    /** A comparison of two lists that is running, and the one around it. */
    private record Comparison(JList left, JList right, Comparison outer) {
    }

    private static final ThreadLocal<Comparison> COMPARISON = new ThreadLocal<>();

    /**
     * Two lists are equal if they have equal elements in the same order. Lists are mutable: a list that is changed while it is a key of
     * a map or an element of a set is not found there anymore, like Java's own lists.
     *
     * @param object the other object
     * @return true if it is a list with equal elements
     */
    @Override
    public boolean equals(final Object object) {
        if (this == object) {
            return true;
        }
        if (!(object instanceof JList other) || list.size() != other.list.size()) {
            return false;
        }
        final Comparison outer = COMPARISON.get();
        for (Comparison running = outer; running != null; running = running.outer) {
            if (running.left == this && running.right == other) {
                return true; // the lists contain themselves: they are equal unless the running comparison finds another difference
            }
        }
        COMPARISON.set(new Comparison(this, other, outer));
        try {
            return list.equals(other.list);
        } finally {
            if (outer == null) {
                COMPARISON.remove();
            } else {
                COMPARISON.set(outer);
            }
        }
    }

    @Override
    public int hashCode() {
        return hashCode(this, 3);
    }

    // Lists, maps and sets nested too deeply only count with their size, because they may contain this list again.
    private static int hashCode(final JanitorObject element, final int depth) {
        if (element instanceof JList nested) {
            int result = nested.list.size();
            if (depth > 0) {
                for (final JanitorObject inner : nested.list) {
                    result = 31 * result + hashCode(inner, depth - 1);
                }
            }
            return result;
        } else if (element instanceof JMap map) {
            int result = map.size();
            if (depth > 0) {
                for (final Map.Entry<JanitorObject, JanitorObject> entry : map.janitorGetHostValue().entrySet()) {
                    result += 31 * hashCode(entry.getKey(), depth - 1) ^ hashCode(entry.getValue(), depth - 1); // in any order
                }
            }
            return result;
        } else if (element instanceof JSet set) {
            int result = set.size();
            if (depth > 0) {
                for (final JanitorObject inner : set.janitorGetHostValue()) {
                    result += hashCode(inner, depth - 1); // in any order
                }
            }
            return result;
        }
        return Objects.hashCode(element);
    }

    @Override
    public String toString() {
        return list.toString();
    }

    /**
     * The text of this list for scripts: the texts its elements have for scripts, in brackets.
     * @return the text
     */
    @Override
    public @NotNull String janitorToString() {
        final StringJoiner joiner = new StringJoiner(", ", "[", "]");
        for (final JanitorObject element : list) {
            joiner.add(element == null ? "null" : element.janitorToString());
        }
        return joiner.toString();
    }

    /**
     * Exports this list as JSON, using the current environment.
     * @return the JSON text
     * @throws JsonException if the export fails
     */
    public @Language("JSON") String exportToJson() throws JsonException {
        return exportToJson(Janitor.current());
    }

}
