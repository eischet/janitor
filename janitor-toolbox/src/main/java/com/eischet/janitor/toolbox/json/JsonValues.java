// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.toolbox.json;

import com.eischet.janitor.toolbox.json.api.JsonException;
import com.eischet.janitor.toolbox.json.api.JsonInputStream;
import com.eischet.janitor.toolbox.json.api.JsonOutputStream;
import com.eischet.janitor.toolbox.json.api.JsonReadMode;
import com.eischet.janitor.toolbox.json.api.JsonStreamFactory;
import com.eischet.janitor.toolbox.json.api.JsonWriteOptions;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * JSON as plain Java values, for Java code that talks to a JSON API without a Janitor runtime: objects are maps, arrays are
 * lists, whole numbers are {@link Long}s when read, all other numbers, also those beyond the range of long, are {@link Double}s,
 * and strings, booleans and null are what they are.
 * <p>
 * The accessors are lenient: a missing key or a value of another type yields null, or an empty map or list, so that
 * reading a deeply nested answer needs no checks in between.
 * </p>
 */
public class JsonValues {

    private JsonValues() {
    }

    /**
     * Parses a JSON text.
     * @param json the text
     * @return a map, a list, a string, a long, a double, a boolean or null
     * @throws JsonException if the text is not valid JSON
     */
    public static @Nullable Object parse(final @NotNull String json) throws JsonException {
        final JsonInputStream in = JsonStreamFactory.defaultFactory().reader(json, JsonReadMode.STRICT);
        return read(in);
    }

    private static @Nullable Object read(final JsonInputStream in) throws JsonException {
        switch (in.peek()) {
            case BEGIN_OBJECT -> {
                final Map<String, Object> map = new LinkedHashMap<>();
                in.beginObject();
                while (in.hasNext()) {
                    final String key = in.nextKey();
                    map.put(key, read(in));
                }
                in.endObject();
                return map;
            }
            case BEGIN_ARRAY -> {
                final List<Object> list = new ArrayList<>();
                in.beginArray();
                while (in.hasNext()) {
                    list.add(read(in));
                }
                in.endArray();
                return list;
            }
            case STRING -> {
                return in.nextString();
            }
            case NUMBER -> {
                return in.nextNumber();
            }
            case BOOLEAN -> {
                return in.nextBoolean();
            }
            case NULL -> {
                in.nextNull();
                return null;
            }
            default -> throw new JsonException("unexpected " + in.peek() + " at " + in.getPath());
        }
    }

    /**
     * Writes a value as JSON text.
     * @param value a map with string keys, a list, a string, a number, a boolean or null, nested as needed
     * @return the JSON text
     * @throws JsonException if there is a value of another type in it
     */
    public static @NotNull String write(final @Nullable Object value) throws JsonException {
        return JsonStreamFactory.defaultFactory().write(JsonWriteOptions.COMPACT, out -> write(out, value));
    }

    private static void write(final JsonOutputStream out, final @Nullable Object value) throws JsonException {
        switch (value) {
            case null -> out.nullValue();
            case Map<?, ?> map -> {
                out.beginObject();
                for (final Map.Entry<?, ?> entry : map.entrySet()) {
                    out.key(String.valueOf(entry.getKey()));
                    write(out, entry.getValue());
                }
                out.endObject();
            }
            case List<?> list -> {
                out.beginArray();
                for (final Object element : list) {
                    write(out, element);
                }
                out.endArray();
            }
            case String text -> out.value(text);
            case Boolean bool -> out.value(bool.booleanValue());
            case Number number -> out.value(number);
            default -> throw new JsonException("cannot write a " + value.getClass().getName() + " as JSON");
        }
    }

    /**
     * Follows keys through nested objects.
     * @param value the value to start with
     * @param keys the keys
     * @return the value at the end of the path, or null if a key is missing or a value on the way is not an object
     */
    public static @Nullable Object get(final @Nullable Object value, final @NotNull String... keys) {
        Object current = value;
        for (final String key : keys) {
            current = current instanceof Map<?, ?> map ? map.get(key) : null;
        }
        return current;
    }

    /**
     * @param value the value to start with
     * @param keys the keys to follow
     * @return the string at the end of the path, or null if there is none
     */
    public static @Nullable String string(final @Nullable Object value, final @NotNull String... keys) {
        return get(value, keys) instanceof String text ? text : null;
    }

    /**
     * @param value the value to start with
     * @param keys the keys to follow
     * @return the number at the end of the path, or null if there is none
     */
    public static @Nullable Double number(final @Nullable Object value, final @NotNull String... keys) {
        return get(value, keys) instanceof Number number ? number.doubleValue() : null;
    }

    /**
     * @param value the value to start with
     * @param keys the keys to follow
     * @return the boolean at the end of the path, or null if there is none
     */
    public static @Nullable Boolean bool(final @Nullable Object value, final @NotNull String... keys) {
        return get(value, keys) instanceof Boolean bool ? bool : null;
    }

    /**
     * @param value the value to start with
     * @param keys the keys to follow
     * @return the elements of the array at the end of the path; empty if there is none
     */
    public static @NotNull List<?> list(final @Nullable Object value, final @NotNull String... keys) {
        return get(value, keys) instanceof List<?> list ? list : List.of();
    }
}
