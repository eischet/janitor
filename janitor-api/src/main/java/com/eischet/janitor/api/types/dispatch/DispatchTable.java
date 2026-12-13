// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.api.types.dispatch;

import com.eischet.janitor.api.Janitor;
import com.eischet.janitor.api.types.JanitorObject;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Dispatch Table variant for most object.
 * <p>
 * The constructors that take a class name, or a Java class whose simple name is used, store it as
 * {@link Janitor.MetaData#CLASS}, the name under which scripts, editors and documentation know the class.
 * </p>
 *
 * @param <T> any type of JanitorObject
 * @see com.eischet.janitor.api.types.composed.JanitorComposed for the main user of this class
 * @see com.eischet.janitor.api.types.wrapped.WrapperDispatchTable for a variant specialized on wrappers
 */
public class DispatchTable<T extends JanitorObject> extends GenericDispatchTable<T> {

    /**
     * Create a "root" dispatch table.
     *
     * @param javaDefaultConstructor a default constructor for the type
     * @param includeApplyMethod     whether to add the apply method with the first writable property
     */
    public DispatchTable(final @Nullable Supplier<T> javaDefaultConstructor, final boolean includeApplyMethod) {
        super(javaDefaultConstructor, includeApplyMethod);
    }

    /**
     * Create a "root" dispatch table.
     *
     * @param javaDefaultConstructor a default constructor for the type
     */
    public DispatchTable(final @Nullable Supplier<T> javaDefaultConstructor) {
        super(javaDefaultConstructor, true);
    }

    /**
     * Create a "root" dispatch table.
     *
     * @param includeApplyMethod whether to add the apply method with the first writable property
     */
    public DispatchTable(final boolean includeApplyMethod) {
        super(null, includeApplyMethod);
    }

    /**
     * Create a "root" dispatch table.
     */
    public DispatchTable() {
        super(null, true);
    }

    /**
     * Create a "child" or "subclass" dispatch table.
     *
     * @param parent             the parent or super "class" dispatch table
     * @param caster             a function to case from our T type to the parent P type, because Java cannot provide this automatically
     * @param includeApplyMethod whether to add the apply method with the first writable property
     * @param <P>                the type of the parent dispatch table
     */
    public <P extends JanitorObject> DispatchTable(final Dispatcher<P> parent, final Function<T, P> caster, final boolean includeApplyMethod) {
        super(parent, caster, includeApplyMethod);
    }

    /**
     * Create a "root" dispatch table for a class named as scripts and documentation see it.
     *
     * @param className              the class name, stored as {@link com.eischet.janitor.api.Janitor.MetaData#CLASS}
     * @param javaDefaultConstructor a default constructor for the type
     * @param includeApplyMethod     whether to add the apply method with the first writable property
     */
    public DispatchTable(final @NotNull String className, final @Nullable Supplier<T> javaDefaultConstructor, final boolean includeApplyMethod) {
        this(javaDefaultConstructor, includeApplyMethod);
        setMetaData(Janitor.MetaData.CLASS, className);
    }

    /**
     * Create a "root" dispatch table, named after the simple name of a Java class.
     *
     * @param type                   the Java class whose simple name becomes the class name
     * @param javaDefaultConstructor a default constructor for the type
     * @param includeApplyMethod     whether to add the apply method with the first writable property
     */
    public DispatchTable(final @NotNull Class<?> type, final @Nullable Supplier<T> javaDefaultConstructor, final boolean includeApplyMethod) {
        this(type.getSimpleName(), javaDefaultConstructor, includeApplyMethod);
    }

    /**
     * Create a "root" dispatch table that adds the apply method with its first writable property, for a class named as scripts and documentation see it.
     *
     * @param className              the class name, stored as {@link com.eischet.janitor.api.Janitor.MetaData#CLASS}
     * @param javaDefaultConstructor a default constructor for the type
     */
    public DispatchTable(final @NotNull String className, final @Nullable Supplier<T> javaDefaultConstructor) {
        this(className, javaDefaultConstructor, true);
    }

    /**
     * Create a "root" dispatch table that adds the apply method with its first writable property, named after the simple name of a Java class.
     *
     * @param type                   the Java class whose simple name becomes the class name
     * @param javaDefaultConstructor a default constructor for the type
     */
    public DispatchTable(final @NotNull Class<?> type, final @Nullable Supplier<T> javaDefaultConstructor) {
        this(type.getSimpleName(), javaDefaultConstructor, true);
    }

    /**
     * Create a "root" dispatch table for a class named as scripts and documentation see it.
     *
     * @param className          the class name, stored as {@link com.eischet.janitor.api.Janitor.MetaData#CLASS}
     * @param includeApplyMethod whether to add the apply method with the first writable property
     */
    public DispatchTable(final @NotNull String className, final boolean includeApplyMethod) {
        this(className, null, includeApplyMethod);
    }

    /**
     * Create a "root" dispatch table, named after the simple name of a Java class.
     *
     * @param type               the Java class whose simple name becomes the class name
     * @param includeApplyMethod whether to add the apply method with the first writable property
     */
    public DispatchTable(final @NotNull Class<?> type, final boolean includeApplyMethod) {
        this(type.getSimpleName(), null, includeApplyMethod);
    }

    /**
     * Create a "root" dispatch table that adds the apply method with its first writable property, for a class named as scripts and documentation see it.
     *
     * @param className the class name, stored as {@link com.eischet.janitor.api.Janitor.MetaData#CLASS}
     */
    public DispatchTable(final @NotNull String className) {
        this(className, null, true);
    }

    /**
     * Create a "root" dispatch table that adds the apply method with its first writable property, named after the simple name of a Java class.
     *
     * @param type the Java class whose simple name becomes the class name
     */
    public DispatchTable(final @NotNull Class<?> type) {
        this(type.getSimpleName(), null, true);
    }

    /**
     * Create a "child" or "subclass" dispatch table for a class named as scripts and documentation see it.
     *
     * @param className          the class name, stored as {@link com.eischet.janitor.api.Janitor.MetaData#CLASS}
     * @param parent             the parent or super "class" dispatch table
     * @param caster             a function to case from our T type to the parent P type, because Java cannot provide this automatically
     * @param includeApplyMethod whether to add the apply method with the first writable property
     * @param <P>                the type of the parent dispatch table
     */
    public <P extends JanitorObject> DispatchTable(final @NotNull String className, final Dispatcher<P> parent, final Function<T, P> caster, final boolean includeApplyMethod) {
        this(parent, caster, includeApplyMethod);
        setMetaData(Janitor.MetaData.CLASS, className);
    }

    /**
     * Create a "child" or "subclass" dispatch table, named after the simple name of a Java class.
     *
     * @param type               the Java class whose simple name becomes the class name
     * @param parent             the parent or super "class" dispatch table
     * @param caster             a function to case from our T type to the parent P type, because Java cannot provide this automatically
     * @param includeApplyMethod whether to add the apply method with the first writable property
     * @param <P>                the type of the parent dispatch table
     */
    public <P extends JanitorObject> DispatchTable(final @NotNull Class<?> type, final Dispatcher<P> parent, final Function<T, P> caster, final boolean includeApplyMethod) {
        this(type.getSimpleName(), parent, caster, includeApplyMethod);
    }

    /**
     * Convenience method to create a new dispatch table that extends this one.
     * <p>
     * Use this in a JanitorComposed constructor when you need to have instance-specific properties, for example.
     * You can then have a static "DISPATCH" and an instance-specific "dispatch" which extends the static one.
     * </p>
     * <p>
     * Subclasses should override this to return their own type.
     * </p>
     *
     * @param includeApplyMethod whether to add the apply method with the first writable property
     * @return a new dispatch table that extends this one
     */
    public DispatchTable<T> extend(final boolean includeApplyMethod) {
        return new DispatchTable<>(this, it -> it, includeApplyMethod);
    }

    /**
     * Creates a new dispatch table that extends this one and adds the apply method with its first writable property.
     * @return a new dispatch table that extends this one
     */
    public DispatchTable<T> extend() {
        return extend(true);
    }

}
