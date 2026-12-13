// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.api.types.wrapped;

import com.eischet.janitor.api.Janitor;
import com.eischet.janitor.api.types.JanitorObject;
import com.eischet.janitor.api.types.dispatch.Dispatcher;
import com.eischet.janitor.api.types.dispatch.GenericDispatchTable;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Dispatch Table Variant for JanitorWrapper descendants.
 * By default, the apply method is added with the first writable property.
 * The constructors that take a class name, or a Java class whose simple name is used, store it as
 * {@link Janitor.MetaData#CLASS}, the name under which scripts, editors and documentation know the class.
 * @param <T> the wrapped type
 */
public class WrapperDispatchTable<T> extends GenericDispatchTable<JanitorWrapper<T>> {

    /**
     * Create a new dispatch table.
     * This is used for "root" objects or for objects where it is not necessary
     * to simulate any form of inheritance.
     * @param javaDefaultConstructor the default constructor for the wrapped type
     */
    public WrapperDispatchTable(final Supplier<JanitorWrapper<T>> javaDefaultConstructor) {
        super(javaDefaultConstructor, true);
    }

    /**
     * Create a new dispatch table.
     * This is used for "root" objects or for objects where it is not necessary
     * to simulate any form of inheritance.
     * @param javaDefaultConstructor the default constructor for the wrapped type
     * @param includeApplyMethod whether to add the apply method with the first writable property
     */
    public WrapperDispatchTable(@Nullable Supplier<JanitorWrapper<T>> javaDefaultConstructor, boolean includeApplyMethod) {
        super(javaDefaultConstructor, includeApplyMethod);
    }

    public WrapperDispatchTable() {
        super(null, true);
    }

    public WrapperDispatchTable(final boolean includeApplyMethod) {
        super(null, includeApplyMethod);
    }

    /**
     * Create a new dispatch table that uses a parent or "super" table to look um super methods.
     * @param parent the parent dispatch table
     * @param caster a function that casts up to the parent type, because Java cannot provide that automatically
     * @param <P> the type of the parent dispatch table
     */
    public <P extends JanitorObject> WrapperDispatchTable(final Dispatcher<P> parent,
                                                          final Function<JanitorWrapper<T>, P> caster) {
        super(parent, caster, true);
    }

    /**
     * Create a new dispatch table that uses a parent or "super" table to look um super methods.
     * @param parent the parent dispatch table
     * @param caster a function that casts up to the parent type, because Java cannot provide that automatically
     * @param includeApplyMethod whether to add the apply method with the first writable property
     * @param <P> the type of the parent dispatch table
     */
    public <P extends JanitorObject> WrapperDispatchTable(final Dispatcher<P> parent,
                                                          final Function<JanitorWrapper<T>, P> caster,
                                                          final boolean includeApplyMethod) {
        super(parent, caster, includeApplyMethod);
    }

    /**
     * Create a new dispatch table for a class named as scripts and documentation see it.
     * @param className the class name, stored as {@link Janitor.MetaData#CLASS}
     */
    public WrapperDispatchTable(final @NotNull String className) {
        this();
        setMetaData(Janitor.MetaData.CLASS, className);
    }

    /**
     * Create a new dispatch table, named after the simple name of a Java class.
     * @param type the Java class whose simple name becomes the class name
     */
    public WrapperDispatchTable(final @NotNull Class<?> type) {
        this(type.getSimpleName());
    }

    /**
     * Create a new dispatch table for a class named as scripts and documentation see it.
     * @param className the class name, stored as {@link Janitor.MetaData#CLASS}
     * @param includeApplyMethod whether to add the apply method with the first writable property
     */
    public WrapperDispatchTable(final @NotNull String className, final boolean includeApplyMethod) {
        this(includeApplyMethod);
        setMetaData(Janitor.MetaData.CLASS, className);
    }

    /**
     * Create a new dispatch table, named after the simple name of a Java class.
     * @param type the Java class whose simple name becomes the class name
     * @param includeApplyMethod whether to add the apply method with the first writable property
     */
    public WrapperDispatchTable(final @NotNull Class<?> type, final boolean includeApplyMethod) {
        this(type.getSimpleName(), includeApplyMethod);
    }

    /**
     * Create a new dispatch table for a class named as scripts and documentation see it.
     * @param className the class name, stored as {@link Janitor.MetaData#CLASS}
     * @param javaDefaultConstructor the default constructor for the wrapped type
     */
    public WrapperDispatchTable(final @NotNull String className, final @Nullable Supplier<JanitorWrapper<T>> javaDefaultConstructor) {
        this(javaDefaultConstructor);
        setMetaData(Janitor.MetaData.CLASS, className);
    }

    /**
     * Create a new dispatch table, named after the simple name of a Java class.
     * @param type the Java class whose simple name becomes the class name
     * @param javaDefaultConstructor the default constructor for the wrapped type
     */
    public WrapperDispatchTable(final @NotNull Class<?> type, final @Nullable Supplier<JanitorWrapper<T>> javaDefaultConstructor) {
        this(type.getSimpleName(), javaDefaultConstructor);
    }

    /**
     * Create a new dispatch table for a class named as scripts and documentation see it.
     * @param className the class name, stored as {@link Janitor.MetaData#CLASS}
     * @param javaDefaultConstructor the default constructor for the wrapped type
     * @param includeApplyMethod whether to add the apply method with the first writable property
     */
    public WrapperDispatchTable(final @NotNull String className, final @Nullable Supplier<JanitorWrapper<T>> javaDefaultConstructor, final boolean includeApplyMethod) {
        this(javaDefaultConstructor, includeApplyMethod);
        setMetaData(Janitor.MetaData.CLASS, className);
    }

    /**
     * Create a new dispatch table, named after the simple name of a Java class.
     * @param type the Java class whose simple name becomes the class name
     * @param javaDefaultConstructor the default constructor for the wrapped type
     * @param includeApplyMethod whether to add the apply method with the first writable property
     */
    public WrapperDispatchTable(final @NotNull Class<?> type, final @Nullable Supplier<JanitorWrapper<T>> javaDefaultConstructor, final boolean includeApplyMethod) {
        this(type.getSimpleName(), javaDefaultConstructor, includeApplyMethod);
    }

    /**
     * Create a new dispatch table for a class named as scripts and documentation see it.
     * @param className the class name, stored as {@link Janitor.MetaData#CLASS}
     * @param parent the parent dispatch table
     * @param caster a function that casts up to the parent type
     * @param <P> the type of the parent dispatch table
     */
    public <P extends JanitorObject> WrapperDispatchTable(final @NotNull String className, final Dispatcher<P> parent, final Function<JanitorWrapper<T>, P> caster) {
        this(parent, caster);
        setMetaData(Janitor.MetaData.CLASS, className);
    }

    /**
     * Create a new dispatch table, named after the simple name of a Java class.
     * @param type the Java class whose simple name becomes the class name
     * @param parent the parent dispatch table
     * @param caster a function that casts up to the parent type
     * @param <P> the type of the parent dispatch table
     */
    public <P extends JanitorObject> WrapperDispatchTable(final @NotNull Class<?> type, final Dispatcher<P> parent, final Function<JanitorWrapper<T>, P> caster) {
        this(type.getSimpleName(), parent, caster);
    }

    /**
     * Create a new dispatch table for a class named as scripts and documentation see it.
     * @param className the class name, stored as {@link Janitor.MetaData#CLASS}
     * @param parent the parent dispatch table
     * @param caster a function that casts up to the parent type
     * @param includeApplyMethod whether to add the apply method with the first writable property
     * @param <P> the type of the parent dispatch table
     */
    public <P extends JanitorObject> WrapperDispatchTable(final @NotNull String className, final Dispatcher<P> parent, final Function<JanitorWrapper<T>, P> caster, final boolean includeApplyMethod) {
        this(parent, caster, includeApplyMethod);
        setMetaData(Janitor.MetaData.CLASS, className);
    }

    /**
     * Create a new dispatch table, named after the simple name of a Java class.
     * @param type the Java class whose simple name becomes the class name
     * @param parent the parent dispatch table
     * @param caster a function that casts up to the parent type
     * @param includeApplyMethod whether to add the apply method with the first writable property
     * @param <P> the type of the parent dispatch table
     */
    public <P extends JanitorObject> WrapperDispatchTable(final @NotNull Class<?> type, final Dispatcher<P> parent, final Function<JanitorWrapper<T>, P> caster, final boolean includeApplyMethod) {
        this(type.getSimpleName(), parent, caster, includeApplyMethod);
    }
}
