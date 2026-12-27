// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.features;

import com.eischet.janitor.runtime.JanitorFormattingLocale;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** The names of months are those of the given locale, whatever the language of the Java VM is. */
public class FormattingLocaleTestCase {

    @ParameterizedTest
    @CsvSource({"en-US, Dec", "fr-FR, déc.", "es-ES, dic", "it-IT, dic", "pl-PL, gru"})
    void namesOfMonths(final String language, final String month) {
        final JanitorFormattingLocale formatting = new JanitorFormattingLocale(Locale.forLanguageTag(language));
        final LocalDateTime time = LocalDateTime.of(2024, 12, 5, 10, 30, 15);
        for (final String text : new String[]{
                formatting.formatDate(time.toLocalDate()),
                formatting.formatDateTime(time),
                formatting.formatDateTime(time.atZone(ZoneId.of("Europe/Berlin"))),
                formatting.formatDateTimeNoSeconds(time)}) {
            assertTrue(text.contains(month), language + ": " + text);
        }
    }

}
