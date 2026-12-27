// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.api.util;

import com.eischet.janitor.api.types.JanitorObject;
import com.eischet.janitor.api.types.builtin.JInt;
import com.eischet.janitor.api.types.builtin.JNull;
import com.eischet.janitor.api.types.functions.JCallable;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

/**
 * Utility methods for objects.
 */
public class ObjectUtilities {

    /**
     * Returns true if the two parameters are different.
     * @param b1 a boolean
     * @param b2 a Boolean
     * @return true if the two parameters are different
     * TODO: this is used in some obscure client code, and should be removed from the API
     */
    public static boolean different(final boolean b1, final Boolean b2) {
        if (b2 == null) {
            return true;
        } else {
            return b1 != b2;
        }
    }

    /**
     * Returns the simple class name of the object or "&lt;null&gt;" if the object is null.
     * @param o an object
     * @return the simple class name of the object or "&lt;null&gt;" if the object is null
     * TODO: should be moved to the implementation, as it's not really useful for API consumers I think
     */
    public static String simpleClassNameOf(final Object o) {
        return o == null ? "<null>" : o.getClass().getSimpleName();
    }

    /**
     * Returns the name of an object's type as scripts know it, e.g. "int", for error messages.
     * @param o an object
     * @return the class name for scripts, or "null" for no object
     */
    public static @NotNull String scriptClassNameOf(final @Nullable Object o) {
        return o == null ? "null" : o instanceof JanitorObject jo ? jo.janitorClassName() : scriptClassNameOf(o.getClass());
    }

    /**
     * Returns the name of a type as scripts know it, e.g. "list" for JList, for error messages.
     * @param cls the Java class
     * @return the name for scripts
     */
    public static @NotNull String scriptClassNameOf(final @NotNull Class<?> cls) {
        final String name = cls.getSimpleName();
        if (cls == JCallable.class) {
            return "function";
        }
        return cls.getPackage() == JanitorObject.class.getPackage() || cls.getPackage() == JInt.class.getPackage()
                ? name.replaceFirst("^J(?=[A-Z])", "").toLowerCase(Locale.ROOT) : name;
    }

    /**
     * Describes a value for error messages, e.g. "17 [int]".
     * @param o an object
     * @return its text and the name of its type, as scripts know them
     */
    public static @NotNull String describe(final @Nullable JanitorObject o) {
        return o == null || o == JNull.NULL ? "null" : o.janitorToString() + " [" + o.janitorClassName() + "]";
    }

}
