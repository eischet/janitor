// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.orm.example;

import com.eischet.dbxs.DatabaseConnection;
import com.eischet.dbxs.SimpleDataManager;
import com.eischet.dbxs.TestDb;
import com.eischet.dbxs.exceptions.DatabaseError;
import com.eischet.dbxs.statements.UpdateStatement;
import com.eischet.janitor.JanitorTest;
import com.eischet.janitor.api.types.JanitorObject;
import com.eischet.janitor.api.types.builtin.JList;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * A lambda finds the same records as a query (dao.select) and as a filter over a list in memory, also where records have no value:
 * "not equal" and "does not match" find them in both.
 */
public class LambdaFilterNullTestCase extends JanitorTest {

    private static final List<String> FILTERS = List.of(
            "a -> a.shortCode != \"A7\"",
            "a -> a.shortCode != \"\"",
            "a -> \"A7\" != a.shortCode",
            "a -> not (a.shortCode == \"A7\")",
            "a -> a.shortCode not in [\"A7\", \"B3\"]",
            "a -> a.shortCode !~ \"*7*\"",
            "a -> a.shortCode !~ \"A7\"",
            "a -> a.name != \"Name 7\" and a.shortCode != \"A7\"",
            "a -> a.shortCode == \"A7\"",
            "a -> a.shortCode ~ \"*7*\"",
            "a -> a.shortCode == null",
            "a -> a.shortCode != null");

    private ArticleDao dao;
    private String rowsAsJson; // the same records for the filter in memory

    @BeforeEach
    void setUpDatabase() throws DatabaseError {
        final SimpleDataManager manager = TestDb.newManager();
        final ExampleDaoCollection collection = new ExampleDaoCollection(manager);
        dao = collection.getArticleDao();
        manager.executeTransaction(conn -> {
            conn.update(UpdateStatement.of("create sequence seq_demo_article_id start with 1"));
            conn.update(UpdateStatement.of("""
                    create table demo_article (
                      article_id bigint primary key,
                      article_key varchar(50),
                      short_code varchar(10),
                      article_name varchar(100),
                      description clob,
                      stock integer,
                      active smallint
                    )"""));
            // 200 articles: every fourth has no short code, every fifth no name
            final StringBuilder json = new StringBuilder("[");
            for (int i = 0; i < 200; i++) {
                final String shortCode = i % 4 == 0 ? null : "ABC".charAt(i % 3) + "" + (i % 10);
                final String name = i % 5 == 0 ? null : "Name " + (i % 10);
                insert(conn, collection, "K" + i, shortCode, name);
                json.append(i == 0 ? "" : ",").append("{\"key\":\"K").append(i).append("\",\"shortCode\":").append(quoted(shortCode))
                        .append(",\"name\":").append(quoted(name)).append("}");
            }
            rowsAsJson = json.append("]").toString();
        });
    }

    private void insert(final DatabaseConnection conn, final ExampleDaoCollection collection, final String key, final String shortCode, final String name) throws DatabaseError {
        final Article article = new Article(collection);
        article.setKey(key);
        article.setShortCode(shortCode);
        article.setName(name);
        article.setStock(1);
        article.setActive(true);
        dao.insert(conn, article);
    }

    private static String quoted(final String text) {
        return text == null ? "null" : "\"" + text + "\"";
    }

    private List<String> keys(final String script) throws Exception {
        final JanitorObject result = evaluate(script, g -> g.bind("articles", dao));
        return ((JList) result).stream().map(article -> ((Article) article).getKey()).sorted().toList();
    }

    @Test
    void aQueryFindsWhatTheSameFilterFindsInMemory() throws Exception {
        for (final String filter : FILTERS) {
            final JanitorObject inMemory = evaluate("return [].parseJson(json).filter(" + filter + ").map(a -> a.key);", g -> g.bind("json", rowsAsJson));
            assertEquals(((JList) inMemory).stream().map(JanitorObject::janitorToString).sorted().toList(), keys("return articles.select(" + filter + ")"), filter);
        }
    }

    @Test
    void notEqualFindsRecordsWithoutAValue() throws Exception {
        // 50 of 200 have no short code; all but those with "A7" are found, with or without a short code
        final long a7 = (long) evaluate("return articles.count(a -> a.shortCode == \"A7\")", g -> g.bind("articles", dao)).janitorGetHostValue();
        assertEquals(200 - a7, evaluate("return articles.count(a -> a.shortCode != \"A7\")", g -> g.bind("articles", dao)).janitorGetHostValue());
        assertEquals(200L, evaluate("return articles.count({field: \"shortCode\", operator: \"doesnotcontain\", valueString: \"nothing\"})", g -> g.bind("articles", dao)).janitorGetHostValue());
    }

}
