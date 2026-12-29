// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.api.metadata;

import com.eischet.janitor.api.Janitor;
import com.eischet.janitor.api.types.JanitorObject;
import com.eischet.janitor.api.types.builtin.*;
import com.eischet.janitor.api.types.dispatch.Dispatcher;
import com.eischet.janitor.api.types.dispatch.HasDispatcher;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import java.util.Objects;

/**
 * The type of a value as tools see it, e.g. an editor that suggests the members of an expression.
 * <p>
 * Janitor is dynamically typed; these types only describe what a method returns or expects
 * ({@link Janitor.MetaData#RETURNS}, {@link Janitor.MetaData#PARAMETERS}), so that tools can follow an expression like
 * {@code orders.select(o -> o.}. They are never checked when a script runs. A type that is not known is {@link #ANY}.
 * </p>
 */
public sealed interface ScriptType {

    /** Nothing is known about the value. */
    ScriptType ANY = new Builtin("any");
    /** A string. */
    ScriptType STRING = new Builtin("string");
    /** An integer. */
    ScriptType INT = new Builtin("int");
    /** A floating point number. */
    ScriptType FLOAT = new Builtin("float");
    /** A boolean. */
    ScriptType BOOL = new Builtin("bool");
    /** A date. */
    ScriptType DATE = new Builtin("date");
    /** A date and time. */
    ScriptType DATETIME = new Builtin("datetime");
    /** A duration. */
    ScriptType DURATION = new Builtin("duration");
    /** Binary data. */
    ScriptType BINARY = new Builtin("binary");
    /** A map. */
    ScriptType MAP = new Builtin("map");
    /** A list of unknown elements. */
    ScriptType LIST = new ListOf(ANY);
    /**
     * The objects that the receiver of the method holds, e.g. the entities of a DAO: the dispatcher that the receiver's
     * dispatcher names in {@link Janitor.MetaData#ENTITY}. Needed where one method is registered for many receivers.
     */
    ScriptType ENTITY = new Entity();

    /**
     * The object the method is called on, e.g. what a builder method returns, so that tools can follow a chain like
     * {@code button.setWidth("10em").}. Like {@link #ENTITY} it depends on the receiver: one method registered at a parent
     * table returns the object of the subclass it is called on.
     */
    ScriptType SELF = new Self();

    /**
     * Replaces {@link #ENTITY} and {@link #SELF} with the objects of a receiver.
     *
     * @param receiver the dispatcher of the object the method is called on, may be null
     * @return the type with the receiver's objects, or {@link #ANY} in place of an entity the receiver does not name and of
     * {@link #SELF} without a receiver
     */
    @NotNull ScriptType resolve(@Nullable Dispatcher<?> receiver);

    /**
     * @return how the type is written for people, e.g. "list&lt;Order&gt;"
     */
    @NotNull String describe();

    /**
     * A built-in type, named like the language reference names it.
     */
    non-sealed class Builtin implements ScriptType {
        private final @NotNull String name;

        /**
         * @param name the name, e.g. "string"
         */
        public Builtin(final @NotNull String name) {
            this.name = name;
        }

        /**
         * @return the name, e.g. "string"
         */
        public @NotNull String getName() {
            return name;
        }

        @Override
        public @NotNull ScriptType resolve(final @Nullable Dispatcher<?> receiver) {
            return this;
        }

        @Override
        public @NotNull String describe() {
            return name;
        }

        @Override
        public boolean equals(final Object other) {
            if (this == other) {
                return true;
            }
            if (!(other instanceof Builtin that)) {
                return false;
            }
            return Objects.equals(name, that.name);
        }

        @Override
        public int hashCode() {
            return Objects.hash(name);
        }

        @Override
        public String toString() {
            return "Builtin[name=" + name + "]";
        }
    }

    /**
     * An object with a dispatcher.
     */
    non-sealed class Of implements ScriptType {
        private final @NotNull String name;
        private final @NotNull Dispatcher<?> dispatcher;

        /**
         * @param name the name shown to people, e.g. the class name
         * @param dispatcher the dispatcher of the objects
         */
        public Of(final @NotNull String name, final @NotNull Dispatcher<?> dispatcher) {
            this.name = name;
            this.dispatcher = dispatcher;
        }

        /**
         * @return the name shown to people, e.g. the class name
         */
        public @NotNull String getName() {
            return name;
        }

        /**
         * @return the dispatcher of the objects
         */
        public @NotNull Dispatcher<?> getDispatcher() {
            return dispatcher;
        }

        @Override
        public @NotNull ScriptType resolve(final @Nullable Dispatcher<?> receiver) {
            return this;
        }

        @Override
        public @NotNull String describe() {
            return name;
        }

        @Override
        public boolean equals(final Object other) {
            if (this == other) {
                return true;
            }
            if (!(other instanceof Of that)) {
                return false;
            }
            return Objects.equals(name, that.name) && Objects.equals(dispatcher, that.dispatcher);
        }

        @Override
        public int hashCode() {
            return Objects.hash(name, dispatcher);
        }

        @Override
        public String toString() {
            return "Of[name=" + name + ", dispatcher=" + dispatcher + "]";
        }
    }

    /**
     * A list.
     */
    non-sealed class ListOf implements ScriptType {
        private final @NotNull ScriptType element;

        /**
         * @param element the type of the elements
         */
        public ListOf(final @NotNull ScriptType element) {
            this.element = element;
        }

        /**
         * @return the type of the elements
         */
        public @NotNull ScriptType getElement() {
            return element;
        }

        @Override
        public @NotNull ScriptType resolve(final @Nullable Dispatcher<?> receiver) {
            return new ListOf(element.resolve(receiver));
        }

        @Override
        public @NotNull String describe() {
            return element == ANY ? "list" : "list<" + element.describe() + ">";
        }

        @Override
        public boolean equals(final Object other) {
            if (this == other) {
                return true;
            }
            if (!(other instanceof ListOf that)) {
                return false;
            }
            return Objects.equals(element, that.element);
        }

        @Override
        public int hashCode() {
            return Objects.hash(element);
        }

        @Override
        public String toString() {
            return "ListOf[element=" + element + "]";
        }
    }

    /**
     * A function, e.g. a lambda passed to a method.
     */
    non-sealed class Function implements ScriptType {
        private final @NotNull List<ScriptType> parameters;
        private final @NotNull ScriptType returns;

        /**
         * @param parameters the types of its parameters
         * @param returns what it returns
         */
        public Function(final @NotNull List<ScriptType> parameters, final @NotNull ScriptType returns) {
            this.parameters = parameters;
            this.returns = returns;
        }

        /**
         * @return the types of its parameters
         */
        public @NotNull List<ScriptType> getParameters() {
            return parameters;
        }

        /**
         * @return what it returns
         */
        public @NotNull ScriptType getReturns() {
            return returns;
        }

        @Override
        public @NotNull ScriptType resolve(final @Nullable Dispatcher<?> receiver) {
            return new Function(parameters.stream().map(p -> p.resolve(receiver)).toList(), returns.resolve(receiver));
        }

        @Override
        public @NotNull String describe() {
            return "function(" + parameters.stream().map(ScriptType::describe).collect(Collectors.joining(", ")) + ") -> " + returns.describe();
        }

        @Override
        public boolean equals(final Object other) {
            if (this == other) {
                return true;
            }
            if (!(other instanceof Function that)) {
                return false;
            }
            return Objects.equals(parameters, that.parameters) && Objects.equals(returns, that.returns);
        }

        @Override
        public int hashCode() {
            return Objects.hash(parameters, returns);
        }

        @Override
        public String toString() {
            return "Function[parameters=" + parameters + ", returns=" + returns + "]";
        }
    }

    /**
     * The objects of the receiver, see {@link #ENTITY}.
     */
    non-sealed class Entity implements ScriptType {
        public Entity() {
        }

        @Override
        public @NotNull ScriptType resolve(final @Nullable Dispatcher<?> receiver) {
            final Dispatcher<?> entity = receiver == null ? null : receiver.getMetaData(Janitor.MetaData.ENTITY);
            return entity == null ? ANY : of(entity);
        }

        @Override
        public @NotNull String describe() {
            return "entity";
        }

        @Override
        public boolean equals(final Object other) {
            return other instanceof Entity;
        }

        @Override
        public int hashCode() {
            return 0;
        }

        @Override
        public String toString() {
            return "Entity[]";
        }
    }

    /**
     * The object the method is called on, see {@link #SELF}.
     */
    non-sealed class Self implements ScriptType {
        public Self() {
        }

        @Override
        public @NotNull ScriptType resolve(final @Nullable Dispatcher<?> receiver) {
            return receiver == null ? ANY : of(receiver);
        }

        @Override
        public @NotNull String describe() {
            return "self";
        }

        @Override
        public boolean equals(final Object other) {
            return other instanceof Self;
        }

        @Override
        public int hashCode() {
            return 0;
        }

        @Override
        public String toString() {
            return "Self[]";
        }
    }

    /**
     * A parameter of a method.
     */
    class Parameter {
        private final @NotNull String name;
        private final @NotNull ScriptType type;

        /**
         * @param name the name, as in the call form of the HELP text
         * @param type its type
         */
        public Parameter(final @NotNull String name, final @NotNull ScriptType type) {
            this.name = name;
            this.type = type;
        }

        /**
         * @return the name, as in the call form of the HELP text
         */
        public @NotNull String getName() {
            return name;
        }

        /**
         * @return its type
         */
        public @NotNull ScriptType getType() {
            return type;
        }

        @Override
        public boolean equals(final Object other) {
            if (this == other) {
                return true;
            }
            if (!(other instanceof Parameter that)) {
                return false;
            }
            return Objects.equals(name, that.name) && Objects.equals(type, that.type);
        }

        @Override
        public int hashCode() {
            return Objects.hash(name, type);
        }

        @Override
        public String toString() {
            return "Parameter[name=" + name + ", type=" + type + "]";
        }
    }

    /**
     * @param dispatcher a dispatcher
     * @return the type of its objects, named by its {@link Janitor.MetaData#CLASS} metadata
     */
    static @NotNull ScriptType of(final @NotNull Dispatcher<?> dispatcher) {
        final String name = dispatcher.getMetaData(Janitor.MetaData.CLASS);
        return new Of(name == null ? "object" : name, dispatcher);
    }

    /**
     * The type of a value that exists already, e.g. a variable an interactive session has defined, so that editors can suggest
     * its members.
     *
     * @param value a value, may be null
     * @return the built-in type of the value, the type of its dispatcher, or {@link #ANY}
     */
    static @NotNull ScriptType ofValue(final @Nullable JanitorObject value) {
        return switch (value) {
            case null -> ANY;
            case JString ignored -> STRING;
            case JInt ignored -> INT;
            case JFloat ignored -> FLOAT;
            case JBool ignored -> BOOL;
            case JDateTime ignored -> DATETIME;
            case JDate ignored -> DATE;
            case JDuration ignored -> DURATION;
            case JList ignored -> LIST;
            case JMap ignored -> MAP;
            case JBinary ignored -> BINARY;
            case JRegex ignored -> new Builtin("regex");
            case HasDispatcher<?> object -> of(object.getDispatcher());
            default -> ANY;
        };
    }

    /**
     * @param element the type of the elements
     * @return a list of them
     */
    static @NotNull ScriptType listOf(final @NotNull ScriptType element) {
        return new ListOf(element);
    }

    /**
     * @param returns    what the function returns
     * @param parameters the types of its parameters
     * @return the function type
     */
    static @NotNull ScriptType function(final @NotNull ScriptType returns, final @NotNull ScriptType... parameters) {
        return new Function(List.of(parameters), returns);
    }

    /**
     * @param parameters the parameters of a method
     * @return them as a list, for {@link Janitor.MetaData#PARAMETERS}
     */
    static @NotNull List<Parameter> parameters(final @NotNull Parameter... parameters) {
        return List.copyOf(Arrays.asList(parameters));
    }

    /**
     * @param name the name
     * @param type the type
     * @return the parameter
     */
    static @NotNull Parameter parameter(final @NotNull String name, final @NotNull ScriptType type) {
        return new Parameter(name, type);
    }
}
