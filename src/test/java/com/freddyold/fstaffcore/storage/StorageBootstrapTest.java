package com.freddyold.fstaffcore.storage;

import org.junit.Test;
import java.sql.DriverManager;
import java.sql.SQLException;
import static org.junit.Assert.*;

/** El arranque solo se acepta despues de crear y migrar el esquema completo. */
public class StorageBootstrapTest {
    @Test public void schemaInitializationIsCompleteAndRepeatable() throws Exception {
        try (var db = DriverManager.getConnection("jdbc:sqlite::memory:")) {
            StorageManager.initializeSchema(db); StorageManager.initializeSchema(db);
            try (var st = db.createStatement()) {
                for (String table : new String[]{"staff_actions", "staff_sessions", "player_bans", "player_mutes", "player_notes",
                        "freeze_snapshots", "player_reports", "player_ips", "easter_egg_triggers"}) {
                    try (var rs = st.executeQuery("SELECT COUNT(*) FROM " + table)) { assertTrue(rs.next()); assertEquals(0, rs.getInt(1)); }
                }
                try (var rs = st.executeQuery("SELECT runtime_source, runtime_created, expires_at, ban_kind, ban_key FROM player_bans")) { assertFalse(rs.next()); }
            }
        }
    }
    @Test public void anIncompatibleSchemaCannotBeReportedAsReady() throws Exception {
        try (var db = DriverManager.getConnection("jdbc:sqlite::memory:"); var st = db.createStatement()) {
            st.execute("CREATE TABLE staff_actions (id INTEGER)");
            try { StorageManager.initializeSchema(db); fail("Debe rechazar un esquema incompatible"); }
            catch (SQLException expected) { assertNotNull(expected.getMessage()); }
        }
    }
    @Test public void aReadOnlyDatabaseRejectsInitializationAndKeepsItsData() throws Exception {
        try (var db = DriverManager.getConnection("jdbc:sqlite::memory:"); var st = db.createStatement()) {
            st.execute("CREATE TABLE saved (value INTEGER)"); st.execute("INSERT INTO saved VALUES (42)");
            st.execute("PRAGMA query_only = ON");
            try { StorageManager.initializeSchema(db); fail("Debe rechazar una base de solo lectura"); }
            catch (SQLException expected) { assertNotNull(expected.getMessage()); }
            try (var rs = st.executeQuery("SELECT value FROM saved")) { assertTrue(rs.next()); assertEquals(42, rs.getInt(1)); }
        }
    }
}
