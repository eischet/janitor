// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.orm.dao;

import com.eischet.dbxs.dialects.DatabaseDialect;
import com.eischet.dbxs.dialects.DatabaseDialectH2;
import com.eischet.dbxs.dialects.DatabaseDialectMicrosoft;
import com.eischet.janitor.orm.filter.FilterExpression;
import com.eischet.janitor.orm.filter.FilterOperator;
import com.eischet.janitor.orm.filter.MalformedExpression;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * A filter that asks for case-sensitive matching gets it on MS SQL Server too, whose usual collations ignore case.
 * Filters that do not ask keep relying on the collation, so that indexes stay usable.
 */
public class FilterSqlCaseTestCase {

    private static final String CASE_SENSITIVE = "name collate Latin1_General_CS_AS";

    private static String sql(final DatabaseDialect dialect, final FilterOperator op, final @Nullable Boolean ignoreCase) throws MalformedExpression {
        final FilterExpression expr = new FilterExpression("name", op, ignoreCase);
        expr.setValueString("Testakte");
        return FilterSql.applyToColumn(dialect, expr, "name", null, null, (e, hint) -> null, prepper -> { });
    }

    @Test
    void msSqlMatchesCaseWhenAsked() throws MalformedExpression {
        final DatabaseDialect mssql = new DatabaseDialectMicrosoft();
        assertEquals(CASE_SENSITIVE + " like ? escape '\\'", sql(mssql, FilterOperator.CONTAINS, false));
        assertEquals(CASE_SENSITIVE + " like ? escape '\\'", sql(mssql, FilterOperator.STARTSWITH, false));
        assertEquals(CASE_SENSITIVE + " like ? escape '\\'", sql(mssql, FilterOperator.ENDSWITH, false));
        assertEquals("(name is null or " + CASE_SENSITIVE + " not like ? escape '\\')", sql(mssql, FilterOperator.DOESNOTCONTAIN, false));
        assertEquals(CASE_SENSITIVE + " = ?", sql(mssql, FilterOperator.EQ, false));
    }

    @Test
    void msSqlKeepsTheCollationOtherwise() throws MalformedExpression {
        final DatabaseDialect mssql = new DatabaseDialectMicrosoft();
        assertEquals("name like ? escape '\\'", sql(mssql, FilterOperator.CONTAINS, null));
        assertEquals("name like ? escape '\\'", sql(mssql, FilterOperator.CONTAINS, true));
        assertEquals("name = ?", sql(mssql, FilterOperator.EQ, null));
    }

    @Test
    void otherDatabasesCompareCaseSensitivelyAnyway() throws MalformedExpression {
        final DatabaseDialect h2 = new DatabaseDialectH2();
        assertEquals("name like ? escape '\\'", sql(h2, FilterOperator.CONTAINS, false));
        assertEquals("name = ?", sql(h2, FilterOperator.EQ, false));
    }
}
