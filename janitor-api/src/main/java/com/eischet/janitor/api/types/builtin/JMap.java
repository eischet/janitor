// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.api.types.builtin;

import com.eischet.janitor.api.Janitor;
import com.eischet.janitor.api.errors.glue.JanitorGlueException;
import com.eischet.janitor.api.JanitorEnvironment;
import com.eischet.janitor.api.JanitorScriptProcess;
import com.eischet.janitor.api.types.*;
import com.eischet.janitor.api.errors.runtime.JanitorArgumentException;
import com.eischet.janitor.api.errors.runtime.JanitorNameException;
import com.eischet.janitor.api.errors.runtime.JanitorRuntimeException;
import com.eischet.janitor.api.errors.runtime.JanitorTypeException;
import com.eischet.janitor.api.types.dispatch.Dispatcher;
import com.eischet.janitor.api.types.wrapped.JanitorWrapper;
import com.eischet.janitor.api.types.wrapped.WrapperDispatchTable;
import com.eischet.janitor.toolbox.json.api.*;
import com.eischet.janitor.toolbox.memory.Keeper;
import org.intellij.lang.annotations.Language;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.Unmodifiable;

import java.util.*;
import java.util.function.Function;
import java.util.function.Consumer;

import static com.eischet.janitor.api.util.ObjectUtilities.simpleClassNameOf;

/**
 * A map object, representing a mutable map of Janitor objects.
 * This is one of the built-in types that Janitor provides automatically.
 */
public class JMap extends JanitorWrapper<Map<JanitorObject, JanitorObject>> implements JIterable, JsonWriter, JsonExportableObject {

    /** Counts the changes that add or remove entries, so that a loop over the map notices them. */
    private int changes;

    /**
     * Create a new JMap.
     */
    private JMap(final @NotNull Dispatcher<JanitorWrapper<Map<JanitorObject, JanitorObject>>> dispatch) {
        super(dispatch, new HashMap<>());
    }


    /**
     * Get the keys of the map.
     *
     * @return the keys
     */
    @Contract(pure = true)
    public @NotNull @Unmodifiable Set<JanitorObject> keySet() {
        return Set.copyOf(wrapped.keySet());
    }

    /**
     * Get the values of the map.
     *
     * @return an unmodifiable copy of the values
     */
    @Contract(pure = true)
    public @NotNull @Unmodifiable Collection<JanitorObject> values() {
        return Collections.unmodifiableList(new ArrayList<>(wrapped.values()));
    }

    /**
     * Get the size of the map.
     *
     * @return the size
     */
    @Contract(pure = true)
    public int size() {
        return wrapped.size();
    }

    /**
     * Iterates over the keys. Adding or removing entries in the meantime makes the iterator fail at its next step.
     *
     * @return the iterator
     */
    @Override
    public Iterator<JanitorObject> getIterator() {
        return new ChangeCheckingIterator(wrapped.keySet().iterator(), () -> changes, "the map was changed while a loop was running over it; loop over a copy instead, e.g. map.keys()");
    }

    private void store(final JanitorObject key, final JanitorObject value) {
        final int size = wrapped.size();
        wrapped.put(key, value);
        if (wrapped.size() != size) {
            ++changes;
        }
    }

    /**
     * Returns the wrapped map itself, not a copy, so changes made through it are visible to scripts and vice versa.
     *
     * @return the wrapped map
     */
    @Contract(pure = true)
    @Override
    public @NotNull Map<JanitorObject, JanitorObject> janitorGetHostValue() {
        return wrapped;
    }

    @Contract(pure = true)
    @Override
    public @NotNull String janitorToString() {
        final StringJoiner joiner = new StringJoiner(", ", "{", "}");
        try (Traversal ignored = Traversal.enter(Traversal.Operation.TEXT, this)) {
            for (final Map.Entry<JanitorObject, JanitorObject> entry : wrapped.entrySet()) {
                final JanitorObject key = entry.getKey();
                final JanitorObject value = entry.getValue();
                joiner.add((key == null ? "null" : key.janitorToString()) + "=" + (value == null ? "null" : value.janitorToString()));
            }
        }
        return joiner.toString();
    }

    @Contract(pure = true)
    @Override
    public boolean janitorIsTrue() {
        return !wrapped.isEmpty();
    }

    @Override
    public @Nullable JanitorObject janitorGetAttribute(final @NotNull JanitorScriptProcess process, final @NotNull String name, final boolean required) throws JanitorRuntimeException {
        @Nullable final JanitorObject attr = super.janitorGetAttribute(process, name, required);
        if (attr != null) {
            return attr;
        }
        // this is very important for cases where the map is supposed to be used as an implicit object and for map.key access within scripts: return the map key by name
        @NotNull final JString nameAsString = Janitor.string(name);
        // return wrapped.get(nameAsString); -- wrong, this returns Java null when the key is missing, but we want Janitor null instead!


        if (!required) {
            return TemporaryAssignable.of(name, wrapped.getOrDefault(nameAsString, Janitor.NULL), new RuntimeConsumer<JanitorObject>() {
                @Override
                public void accept(JanitorObject object) throws Exception {
                    put(nameAsString, object);
                }
            });
        }

        final JanitorObject value = wrapped.get(nameAsString);
        if (value != null) {
            return value;
        }
        if (required) {
            return JNull.NULL; // required lookup: return "Janitor null" for maps
        } else {
            return null; // not a required lookup: return "Java null" so a caller can walk up to the next scope
        }
    }

    /**
     * Put a key-value pair into the map.
     *
     * @param key   the key
     * @param value the value; {@link Janitor#NULL} for null, never Java null
     */
    @Contract(mutates = "this")
    public void put(final String key, final @NotNull JanitorObject value) {
        put(Janitor.nullableString(key), value);
    }

    /**
     * Put a key-value pair into the map, builder style.
     *
     * @param key   the key
     * @param value the value; {@link Janitor#NULL} for null, never Java null
     * @return the same map
     */
    @Contract(mutates = "this")
    public JMap with(final String key, final @NotNull JanitorObject value) {
        put(key, value);
        return this;
    }

    /**
     * Put a key-value pair into the map, builder style.
     *
     * @param key   the key
     * @param value the value
     * @return the same map
     */
    @Contract(mutates = "this")
    public JMap with(final String key, final String value) {
        put(key, value);
        return this;
    }

    /**
     * Put a key-value pair into the map.
     *
     * @param key   the key; {@link Janitor#NULL} for null, never Java null
     * @param value the value; {@link Janitor#NULL} for null, never Java null
     */
    @Contract(mutates = "this")
    public void put(final @NotNull JanitorObject key, final @NotNull JanitorObject value) {
        SelfReferenceException.reject(this, key);
        SelfReferenceException.reject(this, value);
        store(key, value);
    }

    /**
     * Put a key-value pair into the map.
     * This is a helper that maps Java to Janitor for you.
     *
     * @param key   the key
     * @param value the value
     */
    @Contract(mutates = "this")
    public void put(final @NotNull String key, final @Nullable String value) {
        store(Janitor.string(key), Janitor.nullableString(value));
    }

    /**
     * Put a key-value pair into the map.
     * This is a helper that maps Java to Janitor for you.
     *
     * @param key   the key
     * @param value the value
     */
    @Contract(mutates = "this")
    public void put(final @NotNull String key, final boolean value) {
        store(Janitor.string(key), Janitor.toBool(value));
    }

    /**
     * Put a key-value pair into the map.
     * This is a helper that maps Java to Janitor for you.
     *
     * @param key   the key
     * @param value the value
     */
    @Contract(mutates = "this")
    public void put(final @NotNull String key, final int value) {
        store(Janitor.string(key), Janitor.integer(value));
    }

    /**
     * Get a value from the map.
     *
     * @param key the key
     * @return the value, or NULL if the key is not present or if the associated value IS NULL.
     */
    @Contract(pure = true)
    public JanitorObject get(final JanitorObject key) {
        return JanitorEnvironment.orNull(wrapped.get(key));
    }

    /**
     * Check whether the map has an entry for a key.
     *
     * @param key the key
     * @return true if the key is present, even when the associated value IS NULL
     */
    @Contract(pure = true)
    public boolean containsKey(final JanitorObject key) {
        return wrapped.containsKey(key);
    }

    /**
     * Check whether the map has an entry with a value.
     *
     * @param value the value
     * @return true if the value is present
     */
    @Contract(pure = true)
    public boolean containsValue(final JanitorObject value) {
        return wrapped.containsValue(value);
    }

    /**
     * Remove a key and its value from the map.
     *
     * @param key the key
     * @return the value previously stored under the key, or NULL if the key was not present.
     */
    @Contract(mutates = "this")
    public @NotNull JanitorObject remove(final JanitorObject key) {
        final int size = wrapped.size();
        final JanitorObject removed = wrapped.remove(key);
        if (wrapped.size() != size) {
            ++changes;
        }
        return Janitor.nullableObject(removed);
    }

    /**
     * Get a value from the map, adressed by an index, for possible assignment to it, e.g. "foo["bar"] = 'baz'".
     *
     * @param key the key
     * @return an assignable object representing an indexed lookup
     */
    @Contract(pure = true)
    public TemporaryAssignable getIndexed(final @NotNull JanitorObject key) {
        return TemporaryAssignable.of(key.janitorToString(), get(key), value -> put(key, value));
    }

    /** The text of this map for logs and error messages of the host. This never fails, not even if the map contains itself. */
    @Override
    @Contract(pure = true)
    public String toString() {
        try {
            return janitorToString();
        } catch (SelfReferenceException e) {
            return "{...}";
        }
    }

    /**
     * Two maps are equal if they have equal values for equal keys.
     *
     * @param object the other object
     * @return true if it is a map with equal entries
     * @throws SelfReferenceException if the maps contain themselves, unless another difference is found first
     */
    @Override
    public boolean equals(final Object object) {
        if (this == object) {
            return true;
        }
        if (!(object instanceof JMap other) || wrapped.size() != other.wrapped.size()) {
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

    /**
     * Check if the map is empty.
     *
     * @return true if the map is empty
     */
    @Contract(pure = true)
    public boolean isEmpty() {
        return wrapped.isEmpty();
    }

    /**
     * Put all key-value pairs from another map into this map.
     *
     * @param map the other map
     */
    @Contract(mutates = "this")
    public void putAll(final @NotNull JMap map) {
        if (map != this) {
            map.janitorGetHostValue().forEach(this::put);
        }
    }

    /**
     * Remove all key-value pairs from the map, leaving it empty.
     */
    @Contract(mutates = "this")
    public void clear() {
        ++changes;
        wrapped.clear();
    }

    /**
     * Try to assign all fields of this map to a target object.
     *
     * @param process     the script process
     * @param target the target object
     * @throws JanitorNameException if any of the fields cannot be assigned to
     * @throws JanitorRuntimeException if assigning any of the fields failed: the kind of error that assigning it alone would give
     *                              <p>
     *                                                           TODO: this used to be helpful when Janitor was in a very early stage, but should probably be avoided now
     */
    @Contract(mutates = "param2")
    public void applyTo(final JanitorScriptProcess process, final JanitorObject target) throws JanitorRuntimeException {
        final Set<String> notAssignable = new HashSet<>();
        final List<Function<String, JanitorRuntimeException>> failures = new ArrayList<>(); // creates the error to report from a message
        wrapped.forEach((key, value) -> {
            // Look up the property without reading its current value: the getter might be expensive or fail, e.g. for lazily loaded data.
            @Nullable final JanitorObject prop;
            try {
                prop = target.janitorGetAttributeForAssignment(process, key.janitorToString());
            } catch (JanitorRuntimeException lookupError) {
                notAssignable.add("error looking up %s.%s: %s '%s'".formatted(simpleClassNameOf(target), key, simpleClassNameOf(lookupError), lookupError.getMessage()));
                failures.add(message -> lookupError);
                return;
            }
            if (prop instanceof JAssignable assignableProperty) {
                try {
                    if (!assignableProperty.assign(value)) {
                        notAssignable.add("property %s.%s [%s] did not accept type %s".formatted(simpleClassNameOf(target), key, simpleClassNameOf(prop), simpleClassNameOf(value)));
                        failures.add(message -> new JanitorTypeException(process, message));
                    }
                } catch (JanitorGlueException assignmentError) {
                    notAssignable.add("error assigning to %s.%s [%s]: %s '%s'".formatted(simpleClassNameOf(target), key, simpleClassNameOf(prop), simpleClassNameOf(assignmentError), assignmentError.getMessage()));
                    failures.add(message -> assignmentError.getCause() instanceof SelfReferenceException
                            ? new JanitorArgumentException(process, message)
                            : assignmentError.withMessage(message).toRuntimeException(process));
                }
            } else {
                notAssignable.add("property value %s.%s [%s] cannot be assigned to".formatted(simpleClassNameOf(target), key, simpleClassNameOf(prop)));
                failures.addFirst(message -> new JanitorNameException(process, message)); // takes precedence
            }
        });
        if (!notAssignable.isEmpty()) {
            throw failures.getFirst().apply("assigned invalid object properties: " + notAssignable + " to instance of class " + simpleClassNameOf(target));
        }
    }


    @Override
    @Contract(pure = true)
    public @NotNull String janitorClassName() {
        return "map";
    }

    /**
     * Extract a string from the map by key and pass the associated value to the consumer.
     * Do nothing but emit a warning if there's no such key/value.
     *
     * @param process  script
     * @param key      the key
     * @param consumer the consumer of the value
     */
    public void extractString(final JanitorScriptProcess process, final String key, final Consumer<String> consumer) {
        final JanitorObject value = wrapped.get(Janitor.nullableString(key));
        if (value instanceof JString str) {
            consumer.accept(str.janitorGetHostValue());
        } else if (value != null) {
            process.warn(String.format("extractString for key=%s found %s [%s] where a string was expected", key, value, value.getClass()));
        }
    }

    /**
     * Extract a value from the map by key and pass it to the consumer.
     * Do nothing if there's not such value or it is NULL.
     *
     * @param key      the key
     * @param consumer the consumer of the value
     */
    public void extract(final String key, final Consumer<JanitorObject> consumer) {
        final JanitorObject value = wrapped.get(Janitor.nullableString(key));
        if (value != null && value != JNull.NULL) {
            consumer.accept(value);
        }
    }

    /**
     * Get a value from the map by key, or null if there's no such key.
     *
     * @param key the key
     * @return the value, or null if there's no such key
     */
    @Contract(pure = true)
    public @Nullable JanitorObject getNullable(final JString key) {
        return wrapped.getOrDefault(key, null);
    }

    @Contract(pure = true)
    @Override
    public boolean isDefaultOrEmpty() {
        return wrapped.isEmpty();
    }

    @Contract(mutates = "param")
    @Override
    public void writeJson(final JsonOutputStream producer) throws JsonException {
        try (Traversal ignored = Traversal.enter(Traversal.Operation.JSON, this)) {
            writeEntries(producer);
        } catch (SelfReferenceException e) {
            throw new JsonException("cannot write json: " + e.getMessage(), e);
        }
    }

    private void writeEntries(final JsonOutputStream producer) throws JsonException {
        producer.beginObject();

        for (final Map.Entry<JanitorObject, JanitorObject> pair : wrapped.entrySet()) {
            if (pair.getValue() instanceof JsonExportable ex) {
                /*
                For Maps, this is not actually what we want! See MapClassTestCase::serializingDefaultValuesInMapsIsNeeded:

                if (ex.isDefaultOrEmpty()) {
                    continue;
                }
                */
                producer.key(pair.getKey().janitorToString());
                ex.writeJson(producer);
            } else if (pair.getValue() instanceof JsonWriter jw) {
                producer.key(pair.getKey().janitorToString());
                jw.writeJson(producer);
            } else {
                throw new JsonException("cannot write " + pair.getValue() + " as json because it does not implement JsonExportable or JsonWriter");
            }
        }
        producer.endObject();
    }

    /**
     * Creates a new, empty map.
     * @param dispatch the dispatch table for maps
     * @return the new map
     */
    public static JMap newInstance(final WrapperDispatchTable<Map<JanitorObject, JanitorObject>> dispatch) {
        return new JMap(dispatch);
    }

    /**
     * Reads the entries of a JSON object from the stream into this map, adding to or replacing existing entries,
     * using the current environment.
     *
     * @param stream the JSON stream, positioned at the start of an object
     * @throws JsonException if the JSON is malformed, e.g. it's not an object
     * @see #readJson(JanitorEnvironment, JsonInputStream)
     */
    public void readJson(final JsonInputStream stream) throws JsonException {
        readJson(Janitor.current(), stream);
    }

    /**
     * Reads the entries of a JSON object from the stream into this map, adding to or replacing existing entries.
     * Keys and values are created by the given environment, using {@link Janitor#readJsonValue(JanitorEnvironment, JsonInputStream)}.
     *
     * @param environment the environment that creates keys and values, e.g. the one of the running script
     * @param stream the JSON stream, positioned at the start of an object
     * @throws JsonException if the JSON is malformed, e.g. it's not an object
     */
    public void readJson(final @NotNull JanitorEnvironment environment, final JsonInputStream stream) throws JsonException {
        stream.beginObject();
        while (stream.hasNext()) {
            final String key = stream.nextKey();
            put(environment.getBuiltinTypes().nullableString(key), Janitor.readJsonValue(environment, stream));
        }
        stream.endObject();
    }

    /**
     * Exports this map as JSON, using the current environment.
     * @return the JSON text
     * @throws JsonException if the export fails
     */
    public @Language("JSON") String exportToJson() throws JsonException {
        return exportToJson(Janitor.current());
    }

    /**
     * @return a read-only view of this map, which scripts cannot change
     */
    public @NotNull JanitorObject readonlyView() {
        return new JMapReadonly();
    }

    private class JMapReadonly implements JanitorObject {

        @Override
        public @Nullable Object janitorGetHostValue() {
            return JanitorObject.super.janitorGetHostValue();
        }

        @Override
        public @NotNull String janitorToString() {
            return JMap.this.janitorToString() + "[ro]";
        }

        @Override
        public boolean janitorIsTrue() {
            return JanitorObject.super.janitorIsTrue();
        }

        @Override
        public @NotNull JanitorObject janitorUnpack() {
            return JanitorObject.super.janitorUnpack();
        }

        @Override
        public @NotNull String janitorClassName() {
            return JanitorObject.super.janitorClassName();
        }

        @Override
        public @NotNull @Unmodifiable List<JanitorObject> janitorUnpackAll() {
            return JanitorObject.super.janitorUnpackAll();
        }

        @Override
        public @Nullable <T extends JanitorObject> T janitorCoerce(@NotNull Class<T> type) {
            return JanitorObject.super.janitorCoerce(type);
        }

        @Override
        public void janitorWarn(@NotNull String message) {
            JanitorObject.super.janitorWarn(message);
        }

        @Override
        public String toString() {
            return JMap.this.toString() + "[ro]";
        }

        @Override
        public @Nullable JanitorObject janitorGetAttribute(final @NotNull JanitorScriptProcess process, final @NotNull String name, final boolean required) throws JanitorRuntimeException {
            // System.out.println("Getting attribute " + name + " from map " + this);
            @Nullable final JanitorObject attr = JMap.super.janitorGetAttribute(process, name, required);
            if (attr != null) {
                // System.out.println("  in super: " + attr);
                return attr;
            }
            @NotNull final JString nameAsString = Janitor.string(name);
            final JanitorObject value = wrapped.get(nameAsString);
            if (value != null) {
                // System.out.println("  in wrapped: " + attr);
                return value;
            }
            if (required) {
                return JNull.NULL; // required lookup: return "Janitor null" for maps
            } else {
                return null; // not a required lookup: return "Java null" so a caller can walk up to the next scope
            }
        }
    }


    /*

            if (implicitObject instanceof JMap map) {
        // when maps grew the shorthand "map.prop = value", this changed lookup semantics in a way that masks away
        // any vars bound at a higher level; we simply restore the old behavior for this case by returning a readonly view
        // of the map
        // System.out.println("Setting implicit object to readonly view of map " + map);
        this.implicitObject = map.readonlyView();
    } else {
        // System.out.println("Setting implicit object to " + implicitObject);
        this.implicitObject = implicitObject;
    }

     */



}
