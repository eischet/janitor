// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.orm.meta;

import com.eischet.dbxs.DataManager;
import com.eischet.dbxs.SimpleDataManager;
import com.eischet.dbxs.TestDb;
import com.eischet.dbxs.exceptions.DatabaseError;
import com.eischet.dbxs.statements.UpdateStatement;
import com.eischet.janitor.JanitorTest;
import com.eischet.janitor.api.errors.runtime.JanitorNativeException;
import com.eischet.janitor.api.errors.runtime.JanitorRuntimeException;
import com.eischet.janitor.api.types.composed.JanitorComposed;
import com.eischet.janitor.api.types.dispatch.DispatchTable;
import com.eischet.janitor.orm.cache.SimpleEntityCache;
import com.eischet.janitor.orm.dao.GenericDao;
import com.eischet.janitor.orm.dao.OptimisticLockError;
import com.eischet.janitor.orm.dao.OrmDaoCollection;
import com.eischet.janitor.orm.dao.Uplink;
import com.eischet.janitor.orm.entity.HasModifiedDate;
import com.eischet.janitor.orm.entity.OrmEntity;
import com.eischet.janitor.orm.entity.Versioned;
import com.eischet.janitor.orm.ref.ForeignKeyNull;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * An explicit partial update writes only the fields it names: whatever else the entity holds in memory, even if it is out of date,
 * leaves the row alone.
 */
public class PartialUpdateTestCase extends JanitorTest {

    static final LocalDateTime FIRST = LocalDateTime.of(2026, 1, 2, 3, 4, 5);
    static final LocalDateTime SECOND = LocalDateTime.of(2026, 6, 7, 8, 9, 10);

    public static class Memo extends JanitorComposed<Memo> implements OrmEntity, HasModifiedDate, Versioned {
        static final ForeignKeyNull<Memo> NULL = new ForeignKeyNull<>(Memo.class);
        public static final EntityDispatchTable<Memo, MemoCollection> DISPATCH = new EntityDispatchTable<>(Memo.class, Memo::new, NULL, MemoCollection::getMemoDao);

        static {
            DISPATCH.dbTable("test_memo", "memo_id", "memo_key", "memo_name", "seq_test_memo_id")
                    .modifiedColumn("modified_at")
                    .versionColumn("version_no");
            DISPATCH.addLongColumn("id", "memo_id", Memo::getId, Memo::setId);
            DISPATCH.addStringColumn("key", "memo_key", Memo::getKey, Memo::setKey, 50);
            DISPATCH.addStringColumn("name", "memo_name", Memo::getName, Memo::setName, 100);
            DISPATCH.addStringColumn("contents", "contents", Memo::getContents, Memo::setContents, 1000);
            DISPATCH.addDateTimeColumn("modifiedDate", "modified_at", Memo::getModifiedDate, Memo::setModifiedDate);
            DISPATCH.addLongColumn("version", "version_no", Memo::getVersion, Memo::setVersion);
            DISPATCH.addStringProperty("label", Memo::getLabel, Memo::setLabel);
            DISPATCH.addMethod("partialUpdate", (self, process, args) -> {
                final MemoDao dao = self.source.getMemoDao();
                final List<String> fields = dao.applyPartialUpdateArguments(process, self, args);
                try {
                    self.source.getDataManager().executeTransaction(conn -> dao.partialUpdate(conn, self, fields));
                } catch (DatabaseError e) {
                    throw new JanitorNativeException(process, e.getMessage(), e);
                }
                return self;
            });
        }

        private final MemoCollection source;
        private long id;
        private String key;
        private String name;
        private String contents;
        private String label;
        private LocalDateTime modifiedDate;
        private long version;

        Memo(final MemoCollection source) {
            super(DISPATCH);
            this.source = source;
        }

        Memo copy() {
            final Memo copy = new Memo(source);
            copy.id = id;
            copy.key = key;
            copy.name = name;
            copy.contents = contents;
            copy.label = label;
            copy.modifiedDate = modifiedDate;
            copy.version = version;
            return copy;
        }

        @Override public long getId() { return id; }
        @Override public void setId(final long id) { this.id = id; }
        @Override public String getKey() { return key; }
        @Override public void setKey(final String key) { this.key = key; }
        @Override public String getName() { return name; }
        @Override public void setName(final String name) { this.name = name; }
        public String getContents() { return contents; }
        public void setContents(final String contents) { this.contents = contents; }
        public String getLabel() { return label; }
        public void setLabel(final String label) { this.label = label; }
        @Override public boolean isSoftDeleted() { return false; }
        @Override public void setSoftDeleted(final boolean softDeleted) { }
        @Override public @Nullable LocalDateTime getModifiedDate() { return modifiedDate; }
        @Override public void setModifiedDate(final @Nullable LocalDateTime updateDate) { this.modifiedDate = updateDate; }
        @Override public long getVersion() { return version; }
        @Override public void setVersion(final long version) { this.version = version; }
    }

    public static class MemoDao extends GenericDao<Memo, MemoCollection> {
        MemoDao(final MemoCollection collection) {
            super(new DispatchTable<MemoDao>(false), collection, Memo.class, Memo.DISPATCH, () -> new Memo(collection));
            enableCache(new SimpleEntityCache<>(Duration.ofMinutes(5), 100));
        }

        @Override protected @NotNull Memo copyForCache(final @NotNull Memo entity) { return entity.copy(); }
        @Override public @NotNull Class<Memo> getEntityClass() { return Memo.class; }
        @Override public @NotNull String getEntityClassName() { return "Memo"; }
    }

    public static class MemoCollection extends OrmDaoCollection<MemoCollection> implements Uplink {
        public static final DispatchTable<MemoCollection> DISPATCH = new DispatchTable<>();

        private final DataManager dataManager;
        private final MemoDao memoDao;
        private Clock clock = Clock.fixed(FIRST.toInstant(ZoneOffset.UTC), ZoneOffset.UTC);

        MemoCollection(final DataManager dataManager) {
            super(DISPATCH, dataManager.getDialect(), null, null);
            this.dataManager = dataManager;
            this.memoDao = new MemoDao(this);
        }

        MemoDao getMemoDao() { return memoDao; }
        @Override public DataManager getDataManager() { return dataManager; }
        @Override public @NotNull Clock getClock() { return clock; }
        void setClock(final LocalDateTime time) { this.clock = Clock.fixed(time.toInstant(ZoneOffset.UTC), ZoneOffset.UTC); }
    }

    private SimpleDataManager manager;
    private MemoCollection collection;
    private MemoDao dao;

    @BeforeEach
    void setUpDatabase() throws DatabaseError {
        manager = TestDb.newManager();
        collection = new MemoCollection(manager);
        dao = collection.getMemoDao();
        manager.executeTransaction(conn -> {
            conn.update(UpdateStatement.of("create sequence seq_test_memo_id start with 1"));
            conn.update(UpdateStatement.of("""
                    create table test_memo (
                      memo_id bigint primary key,
                      memo_key varchar(50),
                      memo_name varchar(100),
                      contents varchar(1000),
                      modified_at timestamp,
                      version_no bigint
                    )"""));
        });
    }

    private Memo insert(final String key, final String name, final String contents) throws DatabaseError {
        final Memo memo = new Memo(collection);
        memo.setKey(key);
        memo.setName(name);
        memo.setContents(contents);
        manager.executeTransaction(conn -> dao.insert(conn, memo));
        return memo;
    }

    /** A copy of the row as it is in the database, past the cache. */
    private Memo load(final long id) throws DatabaseError {
        return manager.callTransaction(conn -> dao.findByIdIgnoringCache(conn, id));
    }

    private void partialUpdate(final Memo memo, final String... fields) throws DatabaseError {
        manager.executeTransaction(conn -> dao.partialUpdate(conn, memo, List.of(fields)));
    }

    @Test
    public void onlyTheNamedFieldsAreWrittenEvenFromAnOutdatedEntity() throws DatabaseError {
        final Memo original = insert("a", "first", "old text");
        final Memo mine = load(original.getId());
        final Memo theirs = load(original.getId());
        theirs.setName("theirs");
        manager.executeTransaction(conn -> dao.update(conn, theirs));

        mine.setContents("new text");
        partialUpdate(mine, "contents");

        final Memo stored = load(original.getId());
        assertEquals("theirs", stored.getName(), "the outdated name in memory must not be written back");
        assertEquals("new text", stored.getContents());
        assertEquals("a", stored.getKey());
    }

    @Test
    public void theVersionCountsUpWithoutBeingChecked() throws DatabaseError {
        final Memo original = insert("b", "first", "old text");
        final Memo mine = load(original.getId());
        final Memo theirs = load(original.getId());
        theirs.setName("theirs");
        manager.executeTransaction(conn -> dao.update(conn, theirs));

        mine.setContents("new text");
        partialUpdate(mine, "contents");
        assertEquals(2, load(original.getId()).getVersion());

        theirs.setContents("their text");
        assertThrows(OptimisticLockError.class, () -> manager.executeTransaction(conn -> dao.update(conn, theirs)),
                "a full update from a copy that predates the partial update must not undo it");
        assertEquals("new text", load(original.getId()).getContents());
    }

    @Test
    public void aFullUpdateAfterAPartialOneWorksIfNobodyElseChangedTheRecord() throws DatabaseError {
        final Memo memo = load(insert("c", "first", "old text").getId());
        memo.setContents("new text");
        partialUpdate(memo, "contents");
        memo.setName("second");
        manager.executeTransaction(conn -> dao.update(conn, memo));

        final Memo stored = load(memo.getId());
        assertEquals("second", stored.getName());
        assertEquals("new text", stored.getContents());
        assertEquals(2, stored.getVersion());
    }

    @Test
    public void theModificationDateIsWritten() throws DatabaseError {
        final Memo memo = load(insert("d", "first", "old text").getId());
        assertEquals(FIRST, memo.getModifiedDate());
        collection.setClock(SECOND);
        memo.setContents("new text");
        partialUpdate(memo, "contents");
        assertEquals(SECOND, load(memo.getId()).getModifiedDate());
    }

    @Test
    public void theCacheDoesNotKeepTheOutdatedFields() throws DatabaseError {
        final Memo original = insert("e", "first", "old text");
        final Memo mine = load(original.getId());
        final Memo theirs = load(original.getId());
        theirs.setName("theirs");
        manager.executeTransaction(conn -> dao.update(conn, theirs));
        assertNotNull(manager.callTransaction(conn -> dao.findById(conn, original.getId())));

        mine.setContents("new text");
        partialUpdate(mine, "contents");

        final Memo found = manager.callTransaction(conn -> dao.findById(conn, original.getId()));
        assertEquals("theirs", found.getName());
        assertEquals("new text", found.getContents());
    }

    @Test
    public void fieldsWithoutTheirOwnColumnAreRefusedAndNothingIsWritten() throws DatabaseError {
        final Memo memo = load(insert("f", "first", "old text").getId());
        memo.setContents("new text");
        for (final String field : List.of("id", "version", "label", "nonsense")) {
            assertThrows(IllegalArgumentException.class, () -> partialUpdate(memo, "contents", field), field);
        }
        assertThrows(IllegalArgumentException.class, () -> partialUpdate(memo));
        assertEquals("old text", load(memo.getId()).getContents());
        assertEquals(0, load(memo.getId()).getVersion());
    }

    @Test
    public void scriptsNameTheFieldsWithKeywordArguments() throws Exception {
        final Memo memo = load(insert("g", "first", "old text").getId());
        evaluate("memo.partialUpdate(contents = \"new text\", name = \"second\")", g -> g.bind("memo", memo));
        final Memo stored = load(memo.getId());
        assertEquals("new text", stored.getContents());
        assertEquals("second", stored.getName());
    }

    @Test
    public void scriptsNameTheFieldsWithAMap() throws Exception {
        final Memo memo = load(insert("h", "first", "old text").getId());
        memo.setName("not to be written");
        evaluate("memo.partialUpdate({contents: \"new text\"})", g -> g.bind("memo", memo));
        final Memo stored = load(memo.getId());
        assertEquals("new text", stored.getContents());
        assertEquals("first", stored.getName());
    }

    @Test
    public void scriptsCannotMixAMapAndKeywordArguments() throws Exception {
        final Memo memo = load(insert("i", "first", "old text").getId());
        assertThrows(JanitorRuntimeException.class,
                () -> evaluate("memo.partialUpdate({contents: \"new text\"}, name = \"second\")", g -> g.bind("memo", memo)));
        assertEquals("old text", load(memo.getId()).getContents());
    }

    @Test
    public void aScriptNamingAnUnknownFieldChangesNeitherTheEntityNorTheRow() throws Exception {
        final Memo memo = load(insert("j", "first", "old text").getId());
        assertThrows(JanitorRuntimeException.class,
                () -> evaluate("memo.partialUpdate(contents = \"new text\", label = \"x\")", g -> g.bind("memo", memo)));
        assertEquals("old text", memo.getContents());
        assertNull(memo.getLabel());
        assertEquals("old text", load(memo.getId()).getContents());
    }
}
