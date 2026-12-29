// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.api;

import com.eischet.janitor.api.credentials.JanitorCredentialProvider;
import com.eischet.janitor.toolbox.time.DateTimeUtils;
import com.eischet.janitor.api.errors.runtime.JanitorRuntimeException;
import com.eischet.janitor.api.i18n.JanitorFormatting;
import com.eischet.janitor.api.metadata.MetaDataKey;
import com.eischet.janitor.api.modules.JanitorModule;
import com.eischet.janitor.api.modules.JanitorModuleRegistration;
import com.eischet.janitor.api.modules.ModuleResolver;
import com.eischet.janitor.api.scopes.VariableScope;
import com.eischet.janitor.api.types.BuiltinTypes;
import com.eischet.janitor.api.types.builtin.JList;
import com.eischet.janitor.api.types.builtin.JMap;
import com.eischet.janitor.api.types.builtin.JNull;
import com.eischet.janitor.api.types.JanitorObject;
import com.eischet.janitor.toolbox.json.api.JsonException;
import com.eischet.janitor.toolbox.json.api.JsonInputStream;
import com.eischet.janitor.toolbox.json.api.JsonOutputSupport;
import com.eischet.janitor.toolbox.json.api.JsonStreamFactory;
import com.eischet.janitor.toolbox.json.api.JsonWriteOptions;
import org.intellij.lang.annotations.Language;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.time.ZoneId;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * The environment in which Janitor scripts run.
 * This is supposed to be provided by the host application, and is used to interact with the Janitor runtime.
 */
@SuppressWarnings("EmptyMethod")
public interface JanitorEnvironment extends JsonOutputSupport {

    /**
     * Helper method: return NULL of the parameter is null, like COALESCE() in SQL.
     * @param obj the object to check
     * @return the object, or NULL if the object is null
     */
    static @NotNull JanitorObject orNull(final @Nullable JanitorObject obj) {
        return obj == null ? JNull.NULL : obj;
    }

    /**
     * Get the formatting object for this environment, for I18N.
     * @return the formatting object
     */
    @NotNull JanitorFormatting getFormatting();

    /**
     * Gets the locale for texts whose format the script chooses: numbers, e.g. "%.2f".format(x), and the names of months and
     * weekdays in date patterns, for writing and for parsing. Without a pattern, {@link #getFormatting()} decides.
     * @return the locale; by default, that of the Java VM
     */
    default @NotNull Locale getLocale() {
        return Locale.getDefault(Locale.Category.FORMAT);
    }

    /**
     * The default time zone of scripts, which every new process takes over; a host can override it per run with
     * {@link JanitorScriptProcess#setZoneId(ZoneId)}. Dates and datetimes have no time zone; this one decides what {@code @now}
     * and {@code @today} are, and how datetimes are converted to and from points in time ({@code epoch},
     * {@code formatAtTimezone}).
     * @return the time zone; by default, that of {@link DateTimeUtils#getZoneId()}
     */
    default @NotNull ZoneId getZoneId() {
        return DateTimeUtils.getZoneId();
    }

    /**
     * Gets host-defined meta-data of this environment. Scripts cannot access it.
     * @param key the key
     * @param <K> the type of the value
     * @return the value, or null if there is none
     */
    <K> @Nullable K getMetaData(final @NotNull MetaDataKey<K> key);

    /**
     * Stores host-defined meta-data on this environment. Every script process sees it, unless it has a value of its own;
     * see {@link JanitorScriptProcess#getMetaData(MetaDataKey)}.
     * @param key the key
     * @param value the value, or null to remove the entry
     * @param <K> the type of the value
     */
    <K> void setMetaData(final @NotNull MetaDataKey<K> key, final @Nullable K value);

    /**
     * Add a module.
     * @param registration the module's registration, i.g. name plus object provider
     */
    @Contract("_ -> this")
    @NotNull JanitorEnvironment addModule(final @NotNull JanitorModuleRegistration registration);

    /**
     * The modules that scripts can import by name, e.g. for editors that suggest them after {@code import}.
     * Modules found by resolvers ({@code import "name" as foo}) are not listed.
     *
     * @return the registrations, in the order they were added
     */
    default @NotNull List<JanitorModuleRegistration> getModuleRegistrations() {
        return List.of();
    }

    /**
     * The resolvers for {@code import "name" as foo}, in the order they are asked, e.g. for editors that describe such modules
     * ({@link ModuleResolver#describeModuleByStringName}).
     *
     * @return the resolvers
     */
    default @NotNull List<ModuleResolver> getModuleResolvers() {
        return List.of();
    }

    /**
     * Register a module resolver, making it available to script code.
     * Resolvers can be used to load modules dynamically, e.g. from a database or whatever suits the use case.
     * This applies to the import syntax that uses strings: import "module-name" as foo;
     *
     * @param resolver a module resolver
     */
    @Contract("_ -> this")
    @NotNull JanitorEnvironment addModuleResolver(final ModuleResolver resolver);

    /**
     * Convert a native object to a script object.
     * @param obj the object to convert
     * @return the converted object
     */
    @Nullable JanitorObject nativeToScript(final @Nullable Object obj);

    /**
     * Return a JSON input stream from the JSON text that tries to ignore errors as much as possible.
     * @param json some JSON code
     * @return a JSON input stream
     */
    @NotNull JsonInputStream getLenientJsonConsumer(final @Language("JSON") String json);

    /**
     * Returns the factory that creates all JSON streams for this environment.
     * @return the JSON stream factory; by default, {@link JsonStreamFactory#defaultFactory()}
     */
    default @NotNull JsonStreamFactory getJsonStreams() {
        return JsonStreamFactory.defaultFactory();
    }


    /**
     * Create a filter predicate from a script.
     * @param name the name of the script
     * @param code the script code
     * @return the filter predicate
     *
     * TODO: remove this; it uses a badly thought out binding
     */
    @Deprecated
    @NotNull FilterPredicate filterScript(String name, @Language("Janitor") String code);

    /**
     * Create a filter predicate from a script.
     * The script will be called on every "test" call of the predicate implementation,
     * passing the test parameter as "value" (called "t" in Predicate, which is unfortunate because
     * it makes it hard to talk about).
     *
     * @param name the name of the script
     * @param code the script code
     * @param setup a callback that receives each process before the script runs, to bind more script variables
     * @return the filter predicate
     */
    @NotNull FilterPredicate filterScript(@NotNull String name, @NotNull @Language("Janitor") String code, @Nullable final Consumer<JanitorScriptProcess> setup);

    /**
     * The default limit for the number of instructions that a script process may run, which every new process takes over;
     * a host can override it per run with {@link JanitorScriptProcess#setMaxInstructionCount(long)}.
     * @return the maximum number of instructions, or 0 for no limit (the default)
     */
    default long getMaxInstructionCount() {
        return 0;
    }

    /**
     * The default limit for the time that a script process may run, which every new process takes over;
     * a host can override it per run with {@link JanitorScriptProcess#setMaxRunTime(Duration)}.
     * @return the maximum run time, or null for no limit (the default)
     */
    default @Nullable Duration getMaxRunTime() {
        return null;
    }

    /**
     * The default options for JSON that scripts create, which every new process takes over;
     * a host can override them per run with {@link JanitorScriptProcess#setJsonWriteOptions(JsonWriteOptions)}.
     * @return the options; by default {@link JsonWriteOptions#COMPACT}
     */
    default @NotNull JsonWriteOptions getJsonWriteOptions() {
        return JsonWriteOptions.COMPACT;
    }


    /**
     * The credentials that scripts can name when a module needs to log in somewhere, e.g. {@code client.credential("API")}
     * in the httpclient module. Scripts never see the secrets themselves.
     * @return the provider, or null if this host offers no credentials (the default)
     */
    default @Nullable JanitorCredentialProvider getCredentialProvider() {
        return null;
    }

    /**
     * Emit a warning message.
     * This may be used by users, but is rather intended for runtimes or scripts to use.
     * @param message the warning message
     */
    void warn(String message);


    /**
     * Access built-in classes like String, Date, etc.
     * @return the built-in classes
     */
    @NotNull BuiltinTypes getBuiltinTypes();

    /**
     * Return the builtin scope, e.g. for adding thing to it.
     * @return the built-in scope
     */
    VariableScope getBuiltinScope();


    /**
     * Parses JSON text to a map.
     * @param json the JSON text
     * @return the map
     * @throws JsonException if the JSON is invalid
     */
    @NotNull
    JMap parseJsonToMap(@Language("JSON") final String json) throws JsonException;

    /**
     * Parses JSON text to a list.
     * @param json the JSON text
     * @return the list
     * @throws JsonException if the JSON is invalid
     */
    @NotNull
    JList parseJsonToList(@Language("JSON") final String json) throws JsonException;

    /**
     * Finds a module by its qualified name, e.g. when a script imports it.
     * @param process the running script process
     * @param name the qualified name of the module
     * @return the module
     * @throws JanitorRuntimeException if there is no such module
     */
    @NotNull
    JanitorModule getModuleByQualifier(final JanitorScriptProcess process, String name) throws JanitorRuntimeException;

    @NotNull JanitorModule getModuleByStringName(final JanitorScriptProcess process, String name) throws JanitorRuntimeException;

    /** Registers all modules that can be discovered automatically, e.g. through the Java service loader. */
    void autoDiscoverModules();


    /**
     * The object whose attributes templates, filter scripts and other scripts that run for an object see as names, after
     * those of that object (see {@code ObjectScope.withTemplateGlobals}); a host can use it for e.g. text macros.
     *
     * @return the object, or null if there is none
     */
    @Nullable JanitorObject getTemplateGlobals();

    /**
     * Sets the object whose attributes templates and scripts that run for an object see as names.
     *
     * @param templateGlobals the object, or null to remove it
     */
    void setTemplateGlobals(@Nullable JanitorObject templateGlobals);
}
