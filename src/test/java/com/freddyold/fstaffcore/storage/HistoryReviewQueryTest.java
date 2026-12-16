package com.freddyold.fstaffcore.storage;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.sql.Connection;
import java.sql.DriverManager;
import java.util.List;

import static com.freddyold.fstaffcore.storage.HistoryEntry.Kind.*;
import static org.junit.Assert.*;

/** The moderation views query SQLite fixtures only, never a server's data. */
public class HistoryReviewQueryTest {
    private Connection database;

    @Before public void setUp() throws Exception {
        database = DriverManager.getConnection("jdbc:sqlite::memory:");
        StorageManager.initializeSchema(database);
        try (var statement = database.createStatement()) {
            statement.executeUpdate("""
                    INSERT INTO player_bans (id,target_uuid,target_name,staff_uuid,staff_name,reason,banned_at,active,expires_at) VALUES
                       (1,'a','Target','m','Staff','Permanent',100,1,0),
                       (2,'a','Target','m','Staff','Expired',130,1,200),
                       (3,'a','Target','m','Staff','Revoked',140,0,0),
                       (4,'a','Target','m','Staff','Before cutoff',99,1,0),
                       (5,'b','Other','m','Staff','Other player',180,1,0)
                    """);
            statement.executeUpdate("""
                    INSERT INTO player_mutes (id,target_uuid,target_name,staff_uuid,staff_name,reason,muted_at,active,expires_at) VALUES
                       (1,'a','Target','m','Staff','Temporary',100,1,201),
                       (2,'a','Target','m','Staff','Same timestamp',100,0,0)
                    """);
            statement.executeUpdate("""
                    INSERT INTO staff_actions (id,staff_uuid,target_uuid,action_type,detail,created_at) VALUES
                       (1,'m','a','SANCTION_KICK','Kick',160),
                       (2,'m','a','STAFF_JOIN','Not a kick',180)
                    """);
            statement.executeUpdate("""
                    INSERT INTO player_notes (id,author_uuid,target_uuid,note,created_at) VALUES
                       (1,'m','a','A note',170),
                       (2,'m','b','Other player note',175)
                    """);
        }
    }

    @After public void close() throws Exception { database.close(); }

    private HistoryRepository.Page page(boolean active, boolean oldest, boolean filters,
                                         HistoryEntry.Kind kind, String reason) throws Exception {
        return HistoryRepository.page(database, "a", kind, reason, 0, 0, filters,
                new HistoryRepository.Filter(100, 200, active, oldest));
    }

    @Test public void windowIncludesItsBoundaryAndSortIsDeterministic() throws Exception {
        var oldest = page(false, true, false, null, null);
        assertEquals(7, oldest.total());
        assertEquals(List.of("BAN-1", "MUTE-1", "MUTE-2", "BAN-2", "BAN-3", "KICK-1", "NOTE-1"), keys(oldest));
        assertEquals(List.of("NOTE-1", "KICK-1", "BAN-3", "BAN-2", "BAN-1", "MUTE-2", "MUTE-1"),
                keys(page(false, false, false, null, null)));
        assertNull(oldest.periodCounts());
        assertEquals(8, HistoryRepository.page(database, "a", null, null, 0, 0, false).total());
    }

    @Test public void activeViewExcludesRevokedExpiredNotesKicksAndOldEntries() throws Exception {
        var active = page(true, true, true, null, null);
        assertEquals(List.of("BAN-1", "MUTE-1"), keys(active));
        assertEquals(List.of("Permanent", "Temporary"), active.reasons());
    }

    @Test public void summaryUsesOnlyTargetAndPeriodNotTheListFilters() throws Exception {
        var limited = page(true, true, true, MUTE, "Temporary");
        assertEquals(1, limited.total());
        assertEquals(new HistoryRepository.Counts(3, 2, 1, 1), limited.periodCounts());
        assertEquals(new HistoryRepository.Counts(0, 0, 0, 0),
                HistoryRepository.page(database, "nobody", null, null, 0, 0, true).periodCounts());
    }

    @Test public void exactLookupRequiresKindTargetAndIDAndSkipsNonKickActions() throws Exception {
        assertEquals("Permanent", HistoryRepository.lookup(database, "a", BAN, 1).reason());
        assertEquals("Temporary", HistoryRepository.lookup(database, "a", MUTE, 1).reason());
        assertEquals("Kick", HistoryRepository.lookup(database, "a", KICK, 1).reason());
        assertEquals("A note", HistoryRepository.lookup(database, "a", NOTE, 1).reason());
        assertEquals("Before cutoff", HistoryRepository.lookup(database, "a", BAN, 4).reason());
        assertNull(HistoryRepository.lookup(database, "a", BAN, 5));
        assertNull(HistoryRepository.lookup(database, "b", NOTE, 1));
        assertNull(HistoryRepository.lookup(database, "a", KICK, 2));
    }

    private static List<String> keys(HistoryRepository.Page page) {
        return page.entries().stream().map(entry -> entry.kind() + "-" + entry.id()).toList();
    }
}
