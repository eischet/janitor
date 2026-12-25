// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.orm.jdbc;

import com.eischet.dbxs.SimpleDataManager;
import com.eischet.dbxs.TestDb;
import com.eischet.dbxs.statements.SelectStatement;
import com.eischet.janitor.JanitorTest;
import com.eischet.janitor.api.Janitor;
import com.eischet.janitor.api.types.JanitorObject;
import com.eischet.janitor.api.types.builtin.JFloat;
import com.eischet.janitor.api.types.builtin.JInt;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;

/** Scripts get whole numbers from the database as they are, e.g. long IDs, as far as they fit into an int; other numbers are floats. */
public class LargeDatabaseNumbersTestCase extends JanitorTest {

    private static JanitorObject select(final String expression) throws Exception {
        final SimpleDataManager manager = TestDb.newManager();
        return manager.callTransaction(conn -> conn.queryForList(new SelectStatement("select " + expression), ps -> { }, SqlTypeJanitorMapper::readForScript))
                .getFirst().get(0);
    }

    @ParameterizedTest
    @ValueSource(longs = {0, 5, -5, 9007199254740991L, 9007199254740992L, 9007199254740993L, -9007199254740993L, 1234567890123456789L, Long.MAX_VALUE, -Long.MAX_VALUE, Long.MIN_VALUE})
    void wholeNumbers(final long number) throws Exception {
        for (final String type : new String[]{"numeric(38, 0)", "decimal(38, 0)", "numeric(38, 4)", "decimal(38, 4)"}) {
            final JanitorObject value = select("cast('" + number + "' as " + type + ")");
            assertEquals(number, assertInstanceOf(JInt.class, value, type).getValue(), type);
        }
    }

    @ParameterizedTest
    @CsvSource({"19.99", "-1.9", "0.0001", "9223372036854775808", "-9223372036854775809", "123456789012345678901234567890"})
    void otherNumbersAreFloats(final String number) throws Exception {
        for (final String type : new String[]{"numeric(38, 4)", "decimal(38, 4)"}) {
            final JanitorObject value = select("cast('" + number + "' as " + type + ")");
            assertEquals(new BigDecimal(number).doubleValue(), assertInstanceOf(JFloat.class, value, type).getValue(), type);
        }
    }

    @Test
    void nothing() throws Exception {
        assertSame(Janitor.NULL, select("cast(null as numeric(38, 0))"));
        assertSame(Janitor.NULL, select("cast(null as decimal(10, 2))"));
    }

}
