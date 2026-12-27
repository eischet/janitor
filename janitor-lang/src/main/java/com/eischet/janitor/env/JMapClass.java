// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.env;

import com.eischet.janitor.api.Janitor;
import com.eischet.janitor.api.JanitorEnvironment;
import com.eischet.janitor.api.JanitorScriptProcess;
import com.eischet.janitor.api.errors.runtime.JanitorArgumentException;
import com.eischet.janitor.api.errors.runtime.JanitorNativeException;
import com.eischet.janitor.api.errors.runtime.JanitorRuntimeException;
import com.eischet.janitor.api.types.JanitorObject;
import com.eischet.janitor.api.types.builtin.JMap;
import com.eischet.janitor.api.types.builtin.JNull;
import com.eischet.janitor.api.types.builtin.JString;
import com.eischet.janitor.api.types.builtin.SelfReferenceException;
import com.eischet.janitor.api.types.functions.JCallArgs;
import com.eischet.janitor.api.types.wrapped.JanitorWrapper;
import com.eischet.janitor.api.types.wrapped.WrapperDispatchTable;
import com.eischet.janitor.compiler.JanitorAntlrCompiler;
import com.eischet.janitor.toolbox.json.api.JsonException;
import com.eischet.janitor.toolbox.json.api.JsonInputStream;
import org.intellij.lang.annotations.Language;

import java.util.Map;

/** Operations for map objects. */
public class JMapClass {

    /**
     * Script method: Convert the map to JSON, which is useful for calling JSON-based APIs from scripts.
     *
     * @param self      the map
     * @param process   the script process
     * @param arguments the arguments
     * @return the JSON string
     * @throws JanitorRuntimeException on errors
     */
    public static JString __toJson(final JanitorWrapper<Map<JanitorObject, JanitorObject>> self, final JanitorScriptProcess process, final JCallArgs arguments) throws JanitorRuntimeException {
        try {
            arguments.require(0);
            return Janitor.string(process.writeJson(((JMap) self)::writeJson));
        } catch (JsonException e) {
            throw new JanitorNativeException(process, "error exporting json", e);
        }
    }

    /**
     * Script method: Parse a JSON string into an existing map.
     *
     * @param self      the map
     * @param process   the script process
     * @param arguments the arguments
     * @return the map itself
     * @throws JanitorRuntimeException on JSON/runtime errors, e.g. the JSON is not a map but a list
     */
    public static JMap __parseJson(final JanitorWrapper<Map<JanitorObject, JanitorObject>> self, final JanitorScriptProcess process, final JCallArgs arguments) throws JanitorRuntimeException {
        try {
            final String json = arguments.require(1).getString(0).janitorGetHostValue();
            if (json == null || json.isBlank()) {
                return (JMap) self;
            }
            // use the script's own environment, not Janitor.current(): hosts may run several differently configured sandboxes
            final JanitorEnvironment environment = process.getEnvironment();
            final JsonInputStream stream = environment.getLenientJsonConsumer(json);
            ((JMap) self).readJson(environment, stream);
            stream.peek(); // fails if there is more text after the value
            return (JMap) self;
        } catch (JsonException e) {
            throw new JanitorNativeException(process, "error parsing json", e);
        }
    }

    /**
     * Script method {@code map.get(key)}: gets the value for a key.
     * @param mapJanitorWrapper the object that the method is called on
     * @param process the running script process
     * @param jCallArgs the call arguments
     * @return the value, or null if there is none
     * @throws JanitorRuntimeException if the call arguments are invalid or the operation fails
     */
    public static JanitorObject __get(JanitorWrapper<Map<JanitorObject, JanitorObject>> mapJanitorWrapper, JanitorScriptProcess process, JCallArgs jCallArgs) throws JanitorRuntimeException {
        final JanitorObject key = jCallArgs.require(1).get(0);
        return ((JMap) mapJanitorWrapper).get(key);
    }

    /**
     * Script method for indexing, e.g. {@code map[key]}: gets the value for a key, in a form that can be assigned to.
     * @param mapJanitorWrapper the object that the method is called on
     * @param process the running script process
     * @param jCallArgs the call arguments
     * @return the value
     * @throws JanitorRuntimeException if the call arguments are invalid or the operation fails
     */
    public static JanitorObject __getIndexed(JanitorWrapper<Map<JanitorObject, JanitorObject>> mapJanitorWrapper, JanitorScriptProcess process, JCallArgs jCallArgs) throws JanitorRuntimeException {
        return ((JMap) mapJanitorWrapper).getIndexed(jCallArgs.require(1).get(0));
    }

    /**
     * Script method {@code map.put(key, value)}: stores a value under a key.
     * @param mapJanitorWrapper the object that the method is called on
     * @param process the running script process
     * @param jCallArgs the call arguments
     * @return null
     * @throws JanitorRuntimeException if the call arguments are invalid or the operation fails
     */
    public static JanitorObject __put(JanitorWrapper<Map<JanitorObject, JanitorObject>> mapJanitorWrapper, JanitorScriptProcess process, JCallArgs jCallArgs) throws JanitorRuntimeException {
        jCallArgs.require(2);
        try {
            ((JMap) mapJanitorWrapper).put(jCallArgs.get(0), jCallArgs.get(1));
        } catch (SelfReferenceException e) {
            throw new JanitorArgumentException(process, e.getMessage());
        }
        return JNull.NULL;
    }

    /**
     * Script method {@code map.remove(key)}: removes the entry for a key, if there is one.
     * @param mapJanitorWrapper the object that the method is called on
     * @param process the running script process
     * @param jCallArgs the call arguments
     * @return the value that was stored under the key, or null if there was none
     * @throws JanitorRuntimeException if the call arguments are invalid or the operation fails
     */
    public static JanitorObject __remove(JanitorWrapper<Map<JanitorObject, JanitorObject>> mapJanitorWrapper, JanitorScriptProcess process, JCallArgs jCallArgs) throws JanitorRuntimeException {
        return ((JMap) mapJanitorWrapper).remove(jCallArgs.require(1).get(0));
    }

    /**
     * Script method {@code map.size()}: the number of entries in this map.
     * @param mapJanitorWrapper the object that the method is called on
     * @param process the running script process
     * @param jCallArgs the call arguments
     * @return the number of entries
     * @throws JanitorRuntimeException if the call arguments are invalid or the operation fails
     */
    public static JanitorObject __size(JanitorWrapper<Map<JanitorObject, JanitorObject>> mapJanitorWrapper, JanitorScriptProcess process, JCallArgs jCallArgs) throws JanitorRuntimeException {
        jCallArgs.require(0);
        return Janitor.integer(((JMap) mapJanitorWrapper).size());
    }

    /**
     * Script method {@code map.isEmpty()}: checks whether this map has no entries.
     * @param mapJanitorWrapper the object that the method is called on
     * @param process the running script process
     * @param jCallArgs the call arguments
     * @return true if the map is empty
     * @throws JanitorRuntimeException if the call arguments are invalid or the operation fails
     */
    public static JanitorObject __isEmpty(JanitorWrapper<Map<JanitorObject, JanitorObject>> mapJanitorWrapper, JanitorScriptProcess process, JCallArgs jCallArgs) throws JanitorRuntimeException {
        jCallArgs.require(0);
        return Janitor.toBool(((JMap) mapJanitorWrapper).isEmpty());
    }

    /**
     * Script method {@code map.keys()}: the keys of this map.
     * @param mapJanitorWrapper the object that the method is called on
     * @param process the running script process
     * @param jCallArgs the call arguments
     * @return a list of the keys
     * @throws JanitorRuntimeException if the call arguments are invalid or the operation fails
     */
    public static JanitorObject __keys(JanitorWrapper<Map<JanitorObject, JanitorObject>> mapJanitorWrapper, JanitorScriptProcess process, JCallArgs jCallArgs) throws JanitorRuntimeException {
        jCallArgs.require(0);
        return Janitor.list(((JMap) mapJanitorWrapper).keySet().stream());
    }

    /**
     * Script method {@code map.values()}: the values of this map.
     * @param mapJanitorWrapper the object that the method is called on
     * @param process the running script process
     * @param jCallArgs the call arguments
     * @return a list of the values
     * @throws JanitorRuntimeException if the call arguments are invalid or the operation fails
     */
    public static JanitorObject __values(JanitorWrapper<Map<JanitorObject, JanitorObject>> mapJanitorWrapper, JanitorScriptProcess process, JCallArgs jCallArgs) throws JanitorRuntimeException {
        jCallArgs.require(0);
        return Janitor.list(((JMap) mapJanitorWrapper).values().stream());
    }

    /**
     * Script method {@code map.containsKey(key)}: checks whether this map has an entry for the key.
     * @param mapJanitorWrapper the object that the method is called on
     * @param process the running script process
     * @param jCallArgs the call arguments
     * @return true if the key was found
     * @throws JanitorRuntimeException if the call arguments are invalid or the operation fails
     */
    public static JanitorObject __containsKey(JanitorWrapper<Map<JanitorObject, JanitorObject>> mapJanitorWrapper, JanitorScriptProcess process, JCallArgs jCallArgs) throws JanitorRuntimeException {
        return Janitor.toBool(((JMap) mapJanitorWrapper).containsKey(jCallArgs.require(1).get(0)));
    }

    /**
     * Script method {@code map.containsValue(value)}: checks whether this map has an entry with the value.
     * @param mapJanitorWrapper the object that the method is called on
     * @param process the running script process
     * @param jCallArgs the call arguments
     * @return true if the value was found
     * @throws JanitorRuntimeException if the call arguments are invalid or the operation fails
     */
    public static JanitorObject __containsValue(JanitorWrapper<Map<JanitorObject, JanitorObject>> mapJanitorWrapper, JanitorScriptProcess process, JCallArgs jCallArgs) throws JanitorRuntimeException {
        return Janitor.toBool(((JMap) mapJanitorWrapper).containsValue(jCallArgs.require(1).get(0)));
    }

    /**
     * Creates a shallow copy of the map.
     *
     * @param self    map
     * @param process process
     * @param args    args, must be empty
     * @return a shallow copy of the map
     * @throws JanitorRuntimeException on runtime errors
     */
    public static JanitorObject __copy(JanitorWrapper<Map<JanitorObject, JanitorObject>> self, JanitorScriptProcess process, JCallArgs args) throws JanitorRuntimeException {
        args.notAllowed();
        final var copy = Janitor.map();
        copy.putAll((JMap) self);
        return copy;
    }

    /**
     * Parse a JSON string into an existing map, adding to or replacing its entries.
     *
     * @param self the map to parse into
     * @param json the JSON string; null or blank strings leave the map unchanged
     * @return the map
     * @throws JsonException on JSON errors
     */
    public static JMap parseJson(final JMap self, @Language("JSON") final String json) throws JsonException {
        if (json == null || json.isBlank()) {
            return self;
        }
        final JsonInputStream reader = Janitor.current().getLenientJsonConsumer(json);
        return parseJson(self, reader);
    }

    /**
     * Parse a JSON object from a stream into an existing map, adding to or replacing its entries.
     * This delegates to {@link JMap#readJson(JsonInputStream)}.
     *
     * @param self the map to parse into
     * @param reader the JSON reader, positioned at the start of an object
     * @return the map
     * @throws JsonException if the JSON is invalid, e.g. it's not really a map
     */
    public static JMap parseJson(final JMap self, final JsonInputStream reader) throws JsonException {
        self.readJson(reader);
        return self;
    }

    /**
     * Script method {@code map.clear()}: removes all entries from this map.
     * @param mapJanitorWrapper the object that the method is called on
     * @param process the running script process
     * @param arguments the call arguments
     * @return null
     * @throws JanitorRuntimeException if the call arguments are invalid or the operation fails
     */
    public static JNull __clear(JanitorWrapper<Map<JanitorObject, JanitorObject>> mapJanitorWrapper, final JanitorScriptProcess process, final JCallArgs arguments) throws JanitorRuntimeException {
        arguments.require(0);
        ((JMap) mapJanitorWrapper).clear();
        return JNull.NULL;
    }

    /**
     * Registers the standard methods and properties of maps.
     * @param mapDispatcher the dispatch table to add them to
     */
    public static void applyDefaults(WrapperDispatchTable<Map<JanitorObject, JanitorObject>> mapDispatcher) {
        // a map has no writable properties, but takes any key: m.apply({a: 1}) sets the entry "a"
        mapDispatcher.addApplyMethod();
        // Every HELP text starts with the call form, "name(arguments): ", which the language reference relies on.
        mapDispatcher.addMethod("toJson", JMapClass::__toJson)
                .setMetaData(Janitor.MetaData.HELP, "toJson(): Returns the map as a JSON string.");
        mapDispatcher.addMethod("parseJson", JMapClass::__parseJson)
                .setMetaData(Janitor.MetaData.HELP, "parseJson(json): Parses a JSON object and puts its entries into this map; returns this map. Text after the object is an error. Usage: {}.parseJson(text).");
        mapDispatcher.addMethod("get", JMapClass::__get)
                .setMetaData(Janitor.MetaData.HELP, "get(key): Returns the value for the key, or null if there is none.");
        mapDispatcher.addMethod(JanitorAntlrCompiler.INDEXED_GET_METHOD, JMapClass::__getIndexed);
        mapDispatcher.addMethod("put", JMapClass::__put)
                .setMetaData(Janitor.MetaData.HELP, "put(key, value): Stores the value under the key, like map[key] = value; returns null.");
        mapDispatcher.addMethod("size", JMapClass::__size)
                .setMetaData(Janitor.MetaData.HELP, "size(): Returns the number of entries.");
        mapDispatcher.addMethod("isEmpty", JMapClass::__isEmpty)
                .setMetaData(Janitor.MetaData.HELP, "isEmpty(): Returns true if the map has no entries.");
        mapDispatcher.addMethod("keys", JMapClass::__keys)
                .setMetaData(Janitor.MetaData.HELP, "keys(): Returns a list of the keys.");
        mapDispatcher.addMethod("values", JMapClass::__values)
                .setMetaData(Janitor.MetaData.HELP, "values(): Returns a list of the values.");
        mapDispatcher.addMethod("containsKey", JMapClass::__containsKey)
                .setMetaData(Janitor.MetaData.HELP, "containsKey(key): Returns true if the map has an entry for the key. Same as the operator: key in map.");
        mapDispatcher.addMethod(Janitor.IN_OPERATOR_METHOD, JMapClass::__containsKey); // like Python, "in" looks at the keys
        mapDispatcher.addMethod("containsValue", JMapClass::__containsValue)
                .setMetaData(Janitor.MetaData.HELP, "containsValue(value): Returns true if an entry has a value equal to the argument.");
        mapDispatcher.addMethod("clear", JMapClass::__clear)
                .setMetaData(Janitor.MetaData.HELP, "clear(): Removes all entries.");
        mapDispatcher.addMethod("copy", JMapClass::__copy)
                .setMetaData(Janitor.MetaData.HELP, "copy(): Returns a shallow copy of the map.");
        mapDispatcher.addMethod("remove", JMapClass::__remove)
                .setMetaData(Janitor.MetaData.HELP, "remove(key): Removes the entry for the key and returns its value, or null if there was none.");
    }
}
