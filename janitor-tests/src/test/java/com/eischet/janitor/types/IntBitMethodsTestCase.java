// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.types;

import com.eischet.janitor.JanitorTest;
import com.eischet.janitor.api.errors.runtime.JanitorArgumentException;
import org.intellij.lang.annotations.Language;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests the methods of integers that work on their 64 bits.
 */
public class IntBitMethodsTestCase extends JanitorTest {

    private void check(final long expected, final @Language("Janitor") String expression) throws Exception {
        assertEquals(expected, evaluate(expression).janitorGetHostValue(), expression);
    }

    private void checkError(final String expectedMessage, final @Language("Janitor") String expression) {
        final JanitorArgumentException e = assertThrows(JanitorArgumentException.class, () -> evaluate(expression), expression);
        assertTrue(e.getMessage().contains(expectedMessage), e.getMessage());
    }

    @Test
    public void combine() throws Exception {
        check(0b1000, "(0b1100).bitAnd(0b1010)");
        check(0b1110, "(0b1100).bitOr(0b1010)");
        check(0b0110, "(0b1100).bitXor(0b1010)");
        check(0xFF, "(-1).bitAnd(0xFF)");
        check(-1, "(0xFFFF_FFFF_0000_0000).bitOr(0xFFFF_FFFF)");
        check(0, "(-7).bitXor(-7)");
    }

    @Test
    public void not() throws Exception {
        check(-1, "(0).bitNot()");
        check(-43, "(42).bitNot()");
        check(Long.MIN_VALUE, "(0x7FFF_FFFF_FFFF_FFFF).bitNot()");
    }

    @Test
    public void shiftLeft() throws Exception {
        check(40, "(5).shiftLeft(3)");
        check(5, "(5).shiftLeft(0)");
        check(Long.MIN_VALUE, "(1).shiftLeft(63)");
        check(-2, "(-1).shiftLeft(1)");
        check(1L << 40, "(1).shiftLeft(40)"); // more than Java's int
    }

    @Test
    public void shiftRight() throws Exception {
        check(5, "(40).shiftRight(3)");
        check(-4, "(-7).shiftRight(1)"); // rounds down, unlike -7 / 2
        check(-1, "(-1).shiftRight(63)");
        check(0, "(1).shiftRight(63)");
    }

    @Test
    public void shiftRightUnsigned() throws Exception {
        check(5, "(40).shiftRightUnsigned(3)");
        check(1, "(-1).shiftRightUnsigned(63)");
        check(-1, "(-1).shiftRightUnsigned(0)");
        check(0xFFFF_FFFFL, "(-1).shiftRightUnsigned(32)");
    }

    /**
     * Java silently uses the number of positions modulo 64, so that shifting by 64 changes nothing.
     */
    @Test
    public void invalidNumberOfPositions() {
        for (final String method : new String[]{"shiftLeft", "shiftRight", "shiftRightUnsigned"}) {
            for (final String positions : new String[]{"-1", "64", "4294967296"}) {
                checkError(method + ": the number of positions must be between 0 and 63, but was " + positions, "(1)." + method + "(" + positions + ")");
            }
        }
    }

    @Test
    public void invalidArguments() {
        for (final String method : new String[]{"bitAnd", "bitOr", "bitXor", "shiftLeft", "shiftRight", "shiftRightUnsigned"}) {
            checkError(method, "(6)." + method + "()");
            checkError(method, "(6)." + method + "(1, 2)");
            checkError(method + ": argument #0 is required to be of type int", "(6)." + method + "(3.0)");
            checkError(method + ": argument #0 is required to be of type int", "(6)." + method + "('3')");
            checkError(method + ": argument #0 is required to be of type int", "(6)." + method + "(null)");
        }
        checkError("bitNot", "(6).bitNot(1)");
    }

}
