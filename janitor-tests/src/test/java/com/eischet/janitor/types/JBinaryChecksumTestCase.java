// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.types;

import com.eischet.janitor.JanitorTest;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Tests that checksums of binary values are the ones other programs calculate.
 */
public class JBinaryChecksumTestCase extends JanitorTest {

    @Test
    public void sha256KeepsLeadingZeros() throws Exception {
        assertEquals("03f99b64c39b8045365568b8962216b011918656b5b1b7d9591fd7edc00c4f1b", evaluate("'janitor37'.toBinaryUtf8().sha256()").janitorGetHostValue());
    }

    @Test
    public void sha256MatchesTheStandardDigest() throws Exception {
        final MessageDigest digest = MessageDigest.getInstance("SHA-256");
        for (int i = 0; i < 500; i++) {
            final String text = "janitor" + i;
            final String expected = HexFormat.of().formatHex(digest.digest(text.getBytes(StandardCharsets.UTF_8)));
            assertEquals(expected, evaluate("'" + text + "'.toBinaryUtf8().sha256()").janitorGetHostValue(), text);
        }
    }

    @Test
    public void sha256OfNoBytesIsEmpty() throws Exception {
        assertEquals("", evaluate("''.toBinaryUtf8().sha256()").janitorGetHostValue());
    }

}
