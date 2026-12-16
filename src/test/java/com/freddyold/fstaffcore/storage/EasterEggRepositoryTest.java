package com.freddyold.fstaffcore.storage;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

import static org.junit.Assert.*;

/** Usa SQLite real para comprobar que solo se devuelve la fila reservada. */
public class EasterEggRepositoryTest {
    private Connection db;
    @Before public void setup() throws Exception {
        db = DriverManager.getConnection("jdbc:sqlite::memory:");
        try (var statement = db.createStatement()) {
            statement.execute("CREATE TABLE easter_egg_triggers (id INTEGER PRIMARY KEY AUTOINCREMENT, easter_egg_id TEXT NOT NULL, player_uuid TEXT NOT NULL, player_ip TEXT, triggered_at INTEGER NOT NULL)");
        }
    }
    @After public void close() throws Exception { db.close(); }
    private int count() throws SQLException {
        try (var statement = db.createStatement(); var rows = statement.executeQuery("SELECT COUNT(*) FROM easter_egg_triggers")) {
            assertTrue(rows.next()); return rows.getInt(1);
        }
    }

    @Test public void existingAccountOrIpCannotClaimAgain() throws Exception {
        var first = EasterEggRepository.claim(db, "freddyold", "a", "192.0.2.1");
        assertNotNull(first);
        assertNull(EasterEggRepository.claim(db, "freddyold", "a", "192.0.2.2"));
        assertNull(EasterEggRepository.claim(db, "freddyold", "b", "192.0.2.1"));
        assertEquals(1, count()); assertTrue(db.getAutoCommit());
    }

    @Test public void releaseRequiresTheRowIdEggAccountAndIpTogether() throws Exception {
        var claim = EasterEggRepository.claim(db, "freddyold", "a", "192.0.2.1");
        for (var wrong : new StorageManager.EasterEggClaim[]{
                new StorageManager.EasterEggClaim(claim.rowId() + 1, "freddyold", "a", "192.0.2.1"),
                new StorageManager.EasterEggClaim(claim.rowId(), "other", "a", "192.0.2.1"),
                new StorageManager.EasterEggClaim(claim.rowId(), "freddyold", "b", "192.0.2.1"),
                new StorageManager.EasterEggClaim(claim.rowId(), "freddyold", "a", "192.0.2.2")})
            assertFalse(EasterEggRepository.release(db, wrong));
        assertEquals(1, count()); assertTrue(EasterEggRepository.release(db, claim)); assertEquals(0, count());
    }

    @Test public void cancelledDeliveryCanRetryButOldTokenCannotDeleteNewClaim() throws Exception {
        var cancelled = EasterEggRepository.claim(db, "freddyold", "a", "192.0.2.1");
        assertTrue(EasterEggRepository.release(db, cancelled));
        var retry = EasterEggRepository.claim(db, "freddyold", "a", "192.0.2.1");
        assertNotNull(retry); assertTrue(retry.rowId() != cancelled.rowId());
        assertFalse(EasterEggRepository.release(db, cancelled)); assertEquals(1, count());
        assertNull(EasterEggRepository.claim(db, "freddyold", "a", "192.0.2.1"));
    }

    @Test public void releaseNeverDeletesAnotherRowWithTheSameTextFields() throws Exception {
        var claim = EasterEggRepository.claim(db, "freddyold", "a", "192.0.2.1");
        try (var statement = db.createStatement()) {
            statement.execute("INSERT INTO easter_egg_triggers (easter_egg_id,player_uuid,player_ip,triggered_at) VALUES ('freddyold','a','192.0.2.1',1)");
        }
        assertTrue(EasterEggRepository.release(db, claim)); assertEquals(1, count());
        assertNull(EasterEggRepository.claim(db, "freddyold", "a", "192.0.2.1"));
    }

    @Test public void nullIpKeepsThePreviousAccountOnlySemanticsAndReleasesExactly() throws Exception {
        var first = EasterEggRepository.claim(db, "freddyold", "a", null);
        assertNotNull(first); assertNotNull(EasterEggRepository.claim(db, "freddyold", "b", null));
        assertTrue(EasterEggRepository.release(db, first)); assertEquals(1, count());
        assertNotNull(EasterEggRepository.claim(db, "freddyold", "a", null));
    }

    @Test public void sqlLikeIdsRemainParameterized() throws Exception {
        var claim = EasterEggRepository.claim(db, "' OR 1=1 --", "a'", "192.0.2.1'");
        assertNotNull(EasterEggRepository.claim(db, "freddyold", "other", "192.0.2.2"));
        assertTrue(EasterEggRepository.release(db, claim)); assertEquals(1, count());
    }

    @Test public void insertionFailureRollsBackAndLeavesConnectionUsable() throws Exception {
        try (var statement = db.createStatement()) {
            statement.execute("CREATE TRIGGER fail_claim BEFORE INSERT ON easter_egg_triggers BEGIN SELECT RAISE(ABORT, 'test'); END");
        }
        try { EasterEggRepository.claim(db, "freddyold", "a", "192.0.2.1"); fail("Se esperaba el fallo SQLite."); }
        catch (SQLException expected) { assertTrue(db.getAutoCommit()); assertEquals(0, count()); }
    }

    @Test public void recordedAndClaimedTriggersShareLookupAndCounting() throws Exception {
        EasterEggRepository.record(db, "one", "a", "192.0.2.1", 1000);
        EasterEggRepository.record(db, "one", "legacy", null, 2000);
        assertTrue(EasterEggRepository.hasTriggered(db, "one", "a", "192.0.2.2"));
        assertTrue(EasterEggRepository.hasTriggered(db, "one", "b", "192.0.2.1"));
        assertTrue(EasterEggRepository.hasTriggered(db, "one", "legacy", null));
        assertFalse(EasterEggRepository.hasTriggered(db, "one", "c", null));
        assertFalse(EasterEggRepository.hasTriggered(db, "two", "a", "192.0.2.1"));
        assertNull(EasterEggRepository.claim(db, "one", "b", "192.0.2.1"));

        var claim = EasterEggRepository.claim(db, "two", "a", "192.0.2.1");
        assertNotNull(claim);
        assertTrue(EasterEggRepository.hasTriggered(db, "two", "a", null));
        assertEquals(2, EasterEggRepository.count(db, "one"));
        assertEquals(1, EasterEggRepository.count(db, "two"));
        assertTrue(EasterEggRepository.release(db, claim));
        assertEquals(0, EasterEggRepository.count(db, "two"));
        assertEquals(2, EasterEggRepository.count(db, "one"));
    }
}
