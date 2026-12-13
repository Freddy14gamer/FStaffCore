package com.freddyold.fstaffcore.storage;

import org.junit.*;
import java.sql.*;
import java.util.HashSet;
import static org.junit.Assert.*;

/** Usa SQLite real para probar filtros, migracion y cambios por identidad. */
public class HistoryRepositoryTest {
    private Connection db;
    @Before public void setup() throws Exception {
        db = DriverManager.getConnection("jdbc:sqlite::memory:");
        try (var st = db.createStatement()) {
            st.execute("CREATE TABLE player_bans (id INTEGER PRIMARY KEY AUTOINCREMENT, target_uuid TEXT NOT NULL, target_name TEXT NOT NULL, staff_uuid TEXT NOT NULL, staff_name TEXT NOT NULL, reason TEXT NOT NULL, duration_label TEXT, banned_at INTEGER, active INTEGER DEFAULT 1, unbanned_by TEXT, unban_reason TEXT, unbanned_at INTEGER)");
            st.execute("CREATE TABLE player_mutes (id INTEGER PRIMARY KEY AUTOINCREMENT, target_uuid TEXT NOT NULL, target_name TEXT NOT NULL, staff_uuid TEXT NOT NULL, staff_name TEXT NOT NULL, reason TEXT NOT NULL, duration_label TEXT, muted_at INTEGER, active INTEGER DEFAULT 1, unmuted_by TEXT, unmute_reason TEXT, unmuted_at INTEGER)");
            st.execute("CREATE TABLE staff_actions (id INTEGER PRIMARY KEY AUTOINCREMENT, staff_uuid TEXT NOT NULL, target_uuid TEXT, action_type TEXT NOT NULL, detail TEXT, created_at INTEGER)");
            st.execute("CREATE TABLE player_notes (id INTEGER PRIMARY KEY AUTOINCREMENT, author_uuid TEXT, target_uuid TEXT, note TEXT, created_at INTEGER)");
            for (int pass = 0; pass < 2; pass++) {
                StorageManager.migrateColumn(st, "player_bans", "ban_kind", "TEXT");
                StorageManager.migrateColumn(st, "player_bans", "ban_key", "TEXT");
                StorageManager.migrateColumn(st, "player_bans", "runtime_source", "TEXT");
                StorageManager.migrateColumn(st, "player_bans", "runtime_reason", "TEXT");
                for (String table : new String[]{"player_bans", "player_mutes"}) {
                    StorageManager.migrateColumn(st, table, "runtime_created", "INTEGER NOT NULL DEFAULT 0");
                    StorageManager.migrateColumn(st, table, "expires_at", "INTEGER NOT NULL DEFAULT 0");
                }
            }
        }
    }
    @Test public void internalEditsDoNotReplaceThePublicBanReason() throws Exception {
        insert(new HistoryEntry(0, HistoryEntry.Kind.BAN, "acc", "Name", "Mod", "private",
                null, 1000, true, null, null, 0, "NAME", "name", 1000, 0, "token", "public"));
        var original = page("acc", null, null, 0, 0).entries().get(0);
        assertTrue(HistoryRepository.change(db, original, "mod", "Mod", "private edit", false));
        var current = HistoryRepository.current(db, original);
        assertEquals("private edit", current.reason());
        assertEquals("public", current.liveReason());
        assertTrue(HistoryRepository.change(db, current, "mod", "Mod", "reviewed", true));
    }

    @Test public void legacyBanKeepsItsLiveIdentityAfterEditing() throws Exception {
        insert(data(HistoryEntry.Kind.BAN,"acc","original",1000,"NAME","name"));
        var old = page("acc", null, null, 0, 0).entries().get(0);
        assertTrue(HistoryRepository.change(db, old, "mod", "Mod", "edit", false));
        assertEquals("original",HistoryRepository.current(db,old).liveReason());
    }

    @After public void close() throws Exception { db.close(); }

    private HistoryEntry data(HistoryEntry.Kind kind, String uuid, String reason, long time, String scope, String key) {
        return new HistoryEntry(0, kind, uuid, "Target", "Staff", reason, "1h", time, true,
                null, null, 0, scope, key, time, time + 3600000, "FStaffCore:" + time);
    }
    private void insert(HistoryEntry entry) throws Exception { HistoryRepository.insert(db, entry, "staff-uuid"); }
    private HistoryRepository.Page page(String uuid, HistoryEntry.Kind kind, String reason, int page, int rp) throws Exception {
        return HistoryRepository.page(db, uuid, kind, reason, page, rp);
    }

    @Test public void paginationIsBoundedAndStableAcrossCategories() throws Exception {
        for (int i = 0; i < 63; i++) insert(data(HistoryEntry.Kind.MUTE, "a", "Reason " + i, 1000 + i, null, null));
        insert(data(HistoryEntry.Kind.BAN, "a", "Ban", 1063, "NAME", "target"));
        try (var st = db.createStatement()) {
            st.execute("INSERT INTO player_notes (author_uuid,target_uuid,note,created_at) VALUES ('staff','a','Note',1063)");
            st.execute("INSERT INTO staff_actions (staff_uuid,target_uuid,action_type,detail,created_at) VALUES ('staff','a','SANCTION_KICK','Kick',1063)");
        }
        var identities = new HashSet<String>();
        for (int p = 0; p < 3; p++) {
            var rows = page("a", null, null, p, 0);
            assertEquals(66, rows.total()); assertEquals(3, rows.pages());
            assertTrue(rows.entries().size() <= 28);
            for (var entry : rows.entries()) assertTrue(identities.add(entry.kind() + ":" + entry.id()));
        }
        assertEquals(66, identities.size());
        assertEquals(2, page("a", null, null, 900, 0).page());
        assertEquals(0, page("missing", null, null, 900, 0).total());
    }

    @Test public void reasonFiltersAreExactAndParameterized() throws Exception {
        String injected = "' OR 1=1 -- <click:run_command:'/op x'>";
        insert(data(HistoryEntry.Kind.BAN, "a", injected, 1000, "NAME", "target"));
        insert(data(HistoryEntry.Kind.MUTE, "a", "Other", 1001, null, null));
        insert(data(HistoryEntry.Kind.BAN, "b", injected, 1002, "NAME", "another"));
        assertEquals(1, page("a", HistoryEntry.Kind.BAN, injected, 0, 0).total());
        assertEquals(0, page("a", HistoryEntry.Kind.MUTE, injected, 0, 0).total());
        assertEquals(2, page("a", null, null, 0, 0).total());
    }

    @Test public void reasonsArePaginatedAndSkippedDuringNormalRefresh() throws Exception {
        for (int i = 0; i < 55; i++) insert(data(HistoryEntry.Kind.MUTE, "a", "R" + i, 1000 + i, null, null));
        var rows = page("a", null, null, 0, 1);
        assertEquals(21, rows.reasons().size()); assertEquals(3, rows.reasonPages());
        assertEquals(13, page("a", null, null, 0, 2).reasons().size());
        assertTrue(HistoryRepository.page(db, "a", null, null, 0, 0, false).reasons().isEmpty());
    }

    @Test public void replacementCannotRevokeNewerRecord() throws Exception {
        insert(data(HistoryEntry.Kind.MUTE, "a", "Old", 1000, null, null));
        var selected = page("a", HistoryEntry.Kind.MUTE, null, 0, 0).entries().get(0);
        insert(data(HistoryEntry.Kind.MUTE, "a", "New", 1001, null, null));
        assertNull(HistoryRepository.current(db, selected));
        assertFalse(HistoryRepository.change(db, selected, "staff", "Staff", "Appeal", true));
        assertTrue(page("a", HistoryEntry.Kind.MUTE, null, 0, 0).entries().get(0).active());
    }

    @Test public void nameAndIpScopesAreIndependentButSharedIpIsNot() throws Exception {
        insert(data(HistoryEntry.Kind.BAN, "a", "Name", 1000, "NAME", "target"));
        var name = page("a", null, null, 0, 0).entries().get(0);
        insert(data(HistoryEntry.Kind.BAN, "a", "IP", 1001, "IP", "192.0.2.1"));
        var ip = page("a", null, null, 0, 0).entries().get(0);
        assertNotNull(HistoryRepository.current(db, name));
        insert(data(HistoryEntry.Kind.BAN, "b", "Shared IP", 1002, "IP", "192.0.2.1"));
        assertNull(HistoryRepository.current(db, ip));
        assertNotNull(HistoryRepository.current(db, name));
        assertTrue(HistoryRepository.change(db, name, "staff", "Staff", "Appeal", true));
        assertTrue(page("b", null, null, 0, 0).entries().get(0).active());
    }

    @Test public void repeatRevocationHasOnlyOneAuditEntry() throws Exception {
        insert(data(HistoryEntry.Kind.BAN, "a", "Original", 1000, "NAME", "target"));
        var selected = page("a", null, null, 0, 0).entries().get(0);
        assertTrue(HistoryRepository.change(db, selected, "staff", "Staff", "Appeal accepted", true));
        assertFalse(HistoryRepository.change(db, selected, "staff", "Staff", "Spam", true));
        var revoked = page("a", null, null, 0, 0).entries().get(0);
        assertFalse(revoked.active()); assertEquals("Appeal accepted", revoked.liftReason());
        try (var st = db.createStatement(); var rs = st.executeQuery("SELECT COUNT(*) FROM staff_actions")) {
            assertTrue(rs.next()); assertEquals(1, rs.getInt(1));
        }
    }

    @Test public void editKeepsDurationAndRecordsOriginalReason() throws Exception {
        insert(data(HistoryEntry.Kind.MUTE, "a", "Original", 1000, null, null));
        var selected = page("a", null, null, 0, 0).entries().get(0);
        assertTrue(HistoryRepository.change(db, selected, "staff", "Staff", "Corrected", false));
        var edited = HistoryRepository.current(db, selected);
        assertEquals("Corrected", edited.reason()); assertEquals(selected.expiresAt(), edited.expiresAt());
        assertEquals(selected.runtimeCreated(), edited.runtimeCreated()); assertFalse(edited.equals(selected));
        assertFalse(HistoryRepository.change(db, selected, "staff", "Staff", "Stale edit", false));
        try (var st = db.createStatement(); var rs = st.executeQuery("SELECT detail FROM staff_actions")) {
            assertTrue(rs.next()); assertTrue(rs.getString(1).contains("Original")); assertTrue(rs.getString(1).contains("Corrected"));
        }
    }

    @Test public void auditFailureRollsBackTheRevocation() throws Exception {
        insert(data(HistoryEntry.Kind.MUTE, "a", "Original", 1000, null, null));
        var selected = page("a", null, null, 0, 0).entries().get(0);
        try (var st = db.createStatement()) { st.execute("CREATE TRIGGER fail_audit BEFORE INSERT ON staff_actions BEGIN SELECT RAISE(ABORT, 'test failure'); END"); }
        try { HistoryRepository.change(db, selected, "staff", "Staff", "Appeal", true); fail("Expected audit failure"); }
        catch (SQLException expected) { assertTrue(db.getAutoCommit()); }
        assertNotNull(HistoryRepository.current(db, selected));
    }

    @Test public void insertionFailureDoesNotRetireExistingSanction() throws Exception {
        insert(data(HistoryEntry.Kind.BAN, "a", "Original", 1000, "NAME", "target"));
        var selected = page("a", null, null, 0, 0).entries().get(0);
        try { insert(data(HistoryEntry.Kind.BAN, "a", null, 1001, "NAME", "target")); fail("Expected constraint failure"); }
        catch (SQLException expected) { assertTrue(db.getAutoCommit()); }
        assertNotNull(HistoryRepository.current(db, selected));
    }

    @Test public void legacyRowsSurviveMigrationButCannotBeChangedBlindly() throws Exception {
        try (var st = db.createStatement()) {
            st.execute("INSERT INTO player_bans (target_uuid,target_name,staff_uuid,staff_name,reason,banned_at) VALUES ('a','Target','staff','Staff','Legacy',1000)");
        }
        var legacy = page("a", null, null, 0, 0).entries().get(0);
        assertEquals("Legacy", legacy.reason()); assertFalse(legacy.editable());
        assertFalse(HistoryRepository.change(db, legacy, "staff", "Staff", "Appeal", true));
    }

    @Test public void wrongTargetCannotModifyAnotherPlayersRow() throws Exception {
        insert(data(HistoryEntry.Kind.MUTE, "a", "Reason", 1000, null, null));
        var row = page("a", null, null, 0, 0).entries().get(0);
        var forged = new HistoryEntry(row.id(), row.kind(), "b", row.targetName(), row.staffName(), row.reason(),
                row.duration(), row.createdAt(), true, null, null, 0, null, null, row.runtimeCreated(), row.expiresAt(), row.runtimeSource());
        assertNull(HistoryRepository.current(db, forged));
        assertFalse(HistoryRepository.change(db, forged, "staff", "Staff", "Forged", true));
        assertTrue(page("a", null, null, 0, 0).entries().get(0).active());
    }
}
