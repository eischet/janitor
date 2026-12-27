// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.env;

import com.eischet.janitor.api.Janitor;
import com.eischet.janitor.api.JanitorScriptProcess;
import com.eischet.janitor.api.errors.runtime.JanitorArgumentException;
import com.eischet.janitor.api.errors.runtime.JanitorRuntimeException;
import com.eischet.janitor.api.types.builtin.JInt;
import com.eischet.janitor.api.types.functions.JCallArgs;
import com.eischet.janitor.api.types.wrapped.JanitorWrapper;
import com.eischet.janitor.api.types.wrapped.WrapperDispatchTable;
import org.jetbrains.annotations.NotNull;

/**
 * Operations for integer objects.
 * The language has no bitwise operators; these methods take their place. They are not called "and", "or" and "not",
 * because these words are keywords.
 */
public class JIntClass {

    /**
     * Gets the only argument, which must be an int. Whole floats are not accepted here, because their bits are something else.
     */
    private static long getBits(final JCallArgs arguments) throws JanitorRuntimeException {
        return arguments.require(1).getRequired(0, JInt.class).getValue();
    }

    /**
     * Gets the only argument, the number of positions to shift by.
     * Java uses this number modulo 64, so that shifting by 64 changes nothing; this is an error here.
     */
    private static int getPositions(final JanitorScriptProcess process, final JCallArgs arguments) throws JanitorRuntimeException {
        final long positions = getBits(arguments);
        if (positions < 0 || positions >= Long.SIZE) {
            throw new JanitorArgumentException(process, "%s: the number of positions must be between 0 and 63, but was %s".formatted(arguments.getFunctionName(), positions));
        }
        return (int) positions;
    }

    /**
     * Script method {@code int.bitAnd(other)}: combines the bits of two numbers with "and".
     * @param self the object that the method is called on
     * @param process the running script process
     * @param arguments the call arguments
     * @return the number with the bits that are set in both numbers
     * @throws JanitorRuntimeException if the call arguments are invalid
     */
    public static @NotNull JInt bitAnd(final @NotNull JanitorWrapper<Long> self, final @NotNull JanitorScriptProcess process, final @NotNull JCallArgs arguments) throws JanitorRuntimeException {
        return process.getBuiltins().integer(self.janitorGetHostValue() & getBits(arguments));
    }

    /**
     * Script method {@code int.bitOr(other)}: combines the bits of two numbers with "or".
     * @param self the object that the method is called on
     * @param process the running script process
     * @param arguments the call arguments
     * @return the number with the bits that are set in at least one of the numbers
     * @throws JanitorRuntimeException if the call arguments are invalid
     */
    public static @NotNull JInt bitOr(final @NotNull JanitorWrapper<Long> self, final @NotNull JanitorScriptProcess process, final @NotNull JCallArgs arguments) throws JanitorRuntimeException {
        return process.getBuiltins().integer(self.janitorGetHostValue() | getBits(arguments));
    }

    /**
     * Script method {@code int.bitXor(other)}: combines the bits of two numbers with "exclusive or".
     * @param self the object that the method is called on
     * @param process the running script process
     * @param arguments the call arguments
     * @return the number with the bits that are set in exactly one of the numbers
     * @throws JanitorRuntimeException if the call arguments are invalid
     */
    public static @NotNull JInt bitXor(final @NotNull JanitorWrapper<Long> self, final @NotNull JanitorScriptProcess process, final @NotNull JCallArgs arguments) throws JanitorRuntimeException {
        return process.getBuiltins().integer(self.janitorGetHostValue() ^ getBits(arguments));
    }

    /**
     * Script method {@code int.bitNot()}: inverts all 64 bits.
     * @param self the object that the method is called on
     * @param process the running script process
     * @param arguments the call arguments
     * @return the number with all bits inverted
     * @throws JanitorRuntimeException if the call arguments are invalid
     */
    public static @NotNull JInt bitNot(final @NotNull JanitorWrapper<Long> self, final @NotNull JanitorScriptProcess process, final @NotNull JCallArgs arguments) throws JanitorRuntimeException {
        arguments.require(0);
        return process.getBuiltins().integer(~self.janitorGetHostValue());
    }

    /**
     * Script method {@code int.shiftLeft(positions)}: moves the bits to the left.
     * @param self the object that the method is called on
     * @param process the running script process
     * @param arguments the call arguments
     * @return the shifted number
     * @throws JanitorRuntimeException if the call arguments are invalid
     */
    public static @NotNull JInt shiftLeft(final @NotNull JanitorWrapper<Long> self, final @NotNull JanitorScriptProcess process, final @NotNull JCallArgs arguments) throws JanitorRuntimeException {
        return process.getBuiltins().integer(self.janitorGetHostValue() << getPositions(process, arguments));
    }

    /**
     * Script method {@code int.shiftRight(positions)}: moves the bits to the right and keeps the sign.
     * @param self the object that the method is called on
     * @param process the running script process
     * @param arguments the call arguments
     * @return the shifted number
     * @throws JanitorRuntimeException if the call arguments are invalid
     */
    public static @NotNull JInt shiftRight(final @NotNull JanitorWrapper<Long> self, final @NotNull JanitorScriptProcess process, final @NotNull JCallArgs arguments) throws JanitorRuntimeException {
        return process.getBuiltins().integer(self.janitorGetHostValue() >> getPositions(process, arguments));
    }

    /**
     * Script method {@code int.shiftRightUnsigned(positions)}: moves the bits to the right and fills up with zeros.
     * @param self the object that the method is called on
     * @param process the running script process
     * @param arguments the call arguments
     * @return the shifted number
     * @throws JanitorRuntimeException if the call arguments are invalid
     */
    public static @NotNull JInt shiftRightUnsigned(final @NotNull JanitorWrapper<Long> self, final @NotNull JanitorScriptProcess process, final @NotNull JCallArgs arguments) throws JanitorRuntimeException {
        return process.getBuiltins().integer(self.janitorGetHostValue() >>> getPositions(process, arguments));
    }

    /**
     * Registers the bit methods of integers.
     * @param intDispatcher the dispatch table to add them to
     */
    public static void applyDefaults(final WrapperDispatchTable<Long> intDispatcher) {
        // Every HELP text starts with the call form, "name(arguments): ", which the language reference relies on.
        intDispatcher.addMethod("bitAnd", JIntClass::bitAnd)
                .setMetaData(Janitor.MetaData.HELP, "bitAnd(other): Returns the bits that are set in both numbers, like a & b in Java.");
        intDispatcher.addMethod("bitOr", JIntClass::bitOr)
                .setMetaData(Janitor.MetaData.HELP, "bitOr(other): Returns the bits that are set in at least one of the numbers, like a | b in Java.");
        intDispatcher.addMethod("bitXor", JIntClass::bitXor)
                .setMetaData(Janitor.MetaData.HELP, "bitXor(other): Returns the bits that are set in exactly one of the numbers, like a ^ b in Java.");
        intDispatcher.addMethod("bitNot", JIntClass::bitNot)
                .setMetaData(Janitor.MetaData.HELP, "bitNot(): Returns the number with all 64 bits inverted, like ~a in Java.");
        intDispatcher.addMethod("shiftLeft", JIntClass::shiftLeft)
                .setMetaData(Janitor.MetaData.HELP, "shiftLeft(positions): Moves the bits to the left by 0 to 63 positions and fills up with zeros, like a << n in Java.");
        intDispatcher.addMethod("shiftRight", JIntClass::shiftRight)
                .setMetaData(Janitor.MetaData.HELP, "shiftRight(positions): Moves the bits to the right by 0 to 63 positions and keeps the sign, like a >> n in Java.");
        intDispatcher.addMethod("shiftRightUnsigned", JIntClass::shiftRightUnsigned)
                .setMetaData(Janitor.MetaData.HELP, "shiftRightUnsigned(positions): Moves the bits to the right by 0 to 63 positions and fills up with zeros, like a >>> n in Java.");
    }

}
