package com.freddyold.fstaffcore.storage;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/** Las consultas traen solo una pagina y siempre usan parametros. */
public final class HistoryRepository {
    public static final int PAGE_SIZE = 28;
    private static final String UNION = """
        SELECT id, 'BAN' kind, target_uuid, target_name, staff_name, reason, duration_label duration,
        banned_at created_at, active, unbanned_by lifted_by, unban_reason lift_reason, unbanned_at lifted_at,
        ban_kind, ban_key, runtime_created, expires_at, runtime_source, runtime_reason FROM player_bans WHERE target_uuid = ?
        UNION ALL
        SELECT id, 'MUTE', target_uuid, target_name, staff_name, reason, duration_label,
        muted_at, active, unmuted_by, unmute_reason, unmuted_at, NULL, NULL, runtime_created, expires_at, NULL, NULL
        FROM player_mutes WHERE target_uuid = ?
        UNION ALL
        SELECT id, 'KICK', target_uuid, NULL, staff_uuid, detail, NULL, created_at, 0,
        NULL, NULL, NULL, NULL, NULL, 0, 0, NULL, NULL FROM staff_actions WHERE target_uuid = ? AND action_type = 'SANCTION_KICK'
        UNION ALL
        SELECT id, 'NOTE', target_uuid, NULL, author_uuid, note, NULL, created_at, 0,
        NULL, NULL, NULL, NULL, NULL, 0, 0, NULL, NULL FROM player_notes WHERE target_uuid = ?
        """;
    private HistoryRepository() { }

    public record Filter(long createdFrom, long now, boolean activeOnly, boolean oldestFirst) {
        public static Filter defaults() { return new Filter(Long.MIN_VALUE, System.currentTimeMillis(), false, false); }
    }

    public record Counts(int bans, int mutes, int kicks, int notes) { }

    public record Page(List<HistoryEntry> entries, int page, int pages, int total,
                       List<String> reasons, int reasonPage, int reasonPages, Counts periodCounts) {
        public Page(List<HistoryEntry> entries, int page, int pages, int total,
                    List<String> reasons, int reasonPage, int reasonPages) {
            this(entries, page, pages, total, reasons, reasonPage, reasonPages, null);
        }
    }

    public static Page page(Connection connection, String uuid, HistoryEntry.Kind kind, String reason,
                            int requested, int reasonPage) throws SQLException {
        return page(connection, uuid, kind, reason, requested, reasonPage, true);
    }

    public static Page page(Connection connection, String uuid, HistoryEntry.Kind kind, String reason,
                            int requested, int reasonPage, boolean includeReasons) throws SQLException {
        return page(connection, uuid, kind, reason, requested, reasonPage, includeReasons, Filter.defaults());
    }

    private static final String WINDOW = " AND COALESCE(created_at, 0) >= ? AND (? = 0 OR "
            + "(kind IN ('BAN', 'MUTE') AND active = 1 AND (expires_at <= 0 OR expires_at > ?)))";

    public static Page page(Connection connection, String uuid, HistoryEntry.Kind kind, String reason,
                            int requested, int reasonPage, boolean includeReasons, Filter filter) throws SQLException {
        String where = " WHERE (? IS NULL OR kind = ?) AND (? IS NULL OR reason = ?)" + WINDOW;
        String from = " FROM (" + UNION + ")";
        int total;
        try (var st = connection.prepareStatement("SELECT COUNT(*)" + from + where)) {
            bind(st, uuid, kind, reason);
            bindWindow(st, 9, filter);
            try (var rs = st.executeQuery()) { total = rs.next() ? rs.getInt(1) : 0; }
        }
        int pages = Math.max(1, (total + PAGE_SIZE - 1) / PAGE_SIZE);
        int page = Math.max(0, Math.min(requested, pages - 1));
        List<HistoryEntry> entries = new ArrayList<>();
        try (var st = connection.prepareStatement("SELECT *" + from + where
                + (filter.oldestFirst() ? " ORDER BY created_at ASC, kind, id ASC" : " ORDER BY created_at DESC, kind, id DESC")
                + " LIMIT ? OFFSET ?")) {
            bind(st, uuid, kind, reason);
            bindWindow(st, 9, filter);
            st.setInt(12, PAGE_SIZE); st.setInt(13, page * PAGE_SIZE);
            try (var rs = st.executeQuery()) { while (rs.next()) entries.add(read(rs)); }
        }
        if (!includeReasons) return new Page(List.copyOf(entries), page, pages, total, List.of(), 0, 1);
        String reasonWhere = " WHERE (? IS NULL OR kind = ?) AND reason IS NOT NULL" + WINDOW;
        int reasonCount;
        try (var st = connection.prepareStatement("SELECT COUNT(DISTINCT reason)" + from + reasonWhere)) {
            bindTarget(st, uuid); st.setString(5, kind == null ? null : kind.name());
            st.setString(6, kind == null ? null : kind.name());
            bindWindow(st, 7, filter);
            try (var rs = st.executeQuery()) { reasonCount = rs.next() ? rs.getInt(1) : 0; }
        }
        int reasonPages = Math.max(1, (reasonCount + 20) / 21);
        int rp = Math.max(0, Math.min(reasonPage, reasonPages - 1));
        List<String> reasons = new ArrayList<>();
        try (var st = connection.prepareStatement("SELECT DISTINCT reason" + from + reasonWhere
                + " ORDER BY reason COLLATE NOCASE LIMIT 21 OFFSET ?")) {
            bindTarget(st, uuid); st.setString(5, kind == null ? null : kind.name());
            st.setString(6, kind == null ? null : kind.name());
            bindWindow(st, 7, filter); st.setInt(10, rp * 21);
            try (var rs = st.executeQuery()) { while (rs.next()) reasons.add(rs.getString(1)); }
        }
        return new Page(List.copyOf(entries), page, pages, total, List.copyOf(reasons), rp, reasonPages,
                counts(connection, uuid, filter.createdFrom()));
    }

    private static void bindWindow(PreparedStatement statement, int start, Filter filter) throws SQLException {
        statement.setLong(start, filter.createdFrom());
        statement.setInt(start + 1, filter.activeOnly() ? 1 : 0);
        statement.setLong(start + 2, filter.now());
    }

    private static Counts counts(Connection connection, String uuid, long from) throws SQLException {
        var totals = new int[HistoryEntry.Kind.values().length];
        try (var st = connection.prepareStatement("SELECT kind, COUNT(*) AS n FROM (" + UNION
                + ") WHERE COALESCE(created_at, 0) >= ? GROUP BY kind")) {
            bindTarget(st, uuid);
            st.setLong(5, from);
            try (var rs = st.executeQuery()) {
                while (rs.next()) totals[HistoryEntry.Kind.valueOf(rs.getString("kind")).ordinal()] = rs.getInt("n");
            }
        }
        return new Counts(totals[HistoryEntry.Kind.BAN.ordinal()], totals[HistoryEntry.Kind.MUTE.ordinal()],
                totals[HistoryEntry.Kind.KICK.ordinal()], totals[HistoryEntry.Kind.NOTE.ordinal()]);
    }

    /** A history ID belongs to one source table and one target, never to the entire server. */
    static HistoryEntry lookup(Connection connection, String uuid, HistoryEntry.Kind kind, long id) throws SQLException {
        try (var st = connection.prepareStatement("SELECT * FROM (" + UNION + ") WHERE kind = ? AND id = ?")) {
            bindTarget(st, uuid);
            st.setString(5, kind.name());
            st.setLong(6, id);
            try (var rs = st.executeQuery()) { return rs.next() ? read(rs) : null; }
        }
    }

    public static HistoryEntry current(Connection connection, HistoryEntry selected) throws SQLException {
        if (selected.kind() != HistoryEntry.Kind.BAN && selected.kind() != HistoryEntry.Kind.MUTE) return null;
        String table = selected.kind() == HistoryEntry.Kind.BAN ? "player_bans" : "player_mutes";
        try (var st = connection.prepareStatement("SELECT * FROM (" + UNION
                + ") WHERE kind = ? AND id = ? AND active = 1 AND id = (SELECT MAX(id) FROM " + table
                + " WHERE active = 1 AND "
                + (selected.kind() == HistoryEntry.Kind.BAN ? "ban_kind = ? AND ban_key = ?" : "target_uuid = ?") + ")")) {
            bindTarget(st, selected.targetUuid()); st.setString(5, selected.kind().name());
            st.setLong(6, selected.id());
            if (selected.kind() == HistoryEntry.Kind.BAN) {
                st.setString(7, selected.banKind()); st.setString(8, selected.banKey());
            } else st.setString(7, selected.targetUuid());
            try (var rs = st.executeQuery()) { return rs.next() ? read(rs) : null; }
        }
    }

    public static void insert(Connection connection, HistoryEntry entry, String staffUuid) throws SQLException {
        boolean ban = entry.kind() == HistoryEntry.Kind.BAN;
        String table = ban ? "player_bans" : "player_mutes";
        String by = ban ? "unbanned_by" : "unmuted_by";
        String why = ban ? "unban_reason" : "unmute_reason";
        String at = ban ? "unbanned_at" : "unmuted_at";
        connection.setAutoCommit(false);
        try {
            // Una sancion nueva sustituye solo la anterior del mismo alcance.
            try (var st = connection.prepareStatement("UPDATE " + table + " SET active = 0, "
                    + by + " = CASE WHEN expires_at > 0 AND expires_at <= ? THEN NULL ELSE ? END, "
                    + why + " = CASE WHEN expires_at > 0 AND expires_at <= ? THEN NULL ELSE ? END, "
                    + at + " = ? WHERE active = 1 AND " + (ban ? "ban_kind = ? AND ban_key = ?" : "target_uuid = ?"))) {
                st.setLong(1, entry.createdAt()); st.setString(2, entry.staffName()); st.setLong(3, entry.createdAt());
                st.setString(4, "Reemplazada por una nueva sancion"); st.setLong(5, entry.createdAt());
                if (ban) { st.setString(6, entry.banKind()); st.setString(7, entry.banKey()); }
                else st.setString(6, entry.targetUuid());
                st.executeUpdate();
            }
            String time = ban ? "banned_at" : "muted_at";
            try (var st = connection.prepareStatement("INSERT INTO " + table
                    + " (target_uuid, target_name, staff_uuid, staff_name, reason, duration_label, " + time
                    + ", runtime_created, expires_at" + (ban ? ", ban_kind, ban_key, runtime_source, runtime_reason" : "")
                    + ") VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?" + (ban ? ", ?, ?, ?, ?" : "") + ")")) {
                st.setString(1, entry.targetUuid()); st.setString(2, entry.targetName()); st.setString(3, staffUuid);
                st.setString(4, entry.staffName()); st.setString(5, entry.reason()); st.setString(6, entry.duration());
                st.setLong(7, entry.createdAt()); st.setLong(8, entry.runtimeCreated()); st.setLong(9, entry.expiresAt());
                if (ban) { st.setString(10, entry.banKind()); st.setString(11, entry.banKey()); st.setString(12, entry.runtimeSource()); st.setString(13, entry.runtimeReason()); }
                st.executeUpdate();
            }
            connection.commit();
        } catch (SQLException error) { connection.rollback(); throw error; }
        finally { connection.setAutoCommit(true); }
    }

    public static boolean change(Connection connection, HistoryEntry selected, String staffUuid,
                                 String staffName, String reason, boolean revoke) throws SQLException {
        if (!selected.editable() || reason == null || reason.isBlank() || reason.length() > 256) return false;
        String table = selected.kind() == HistoryEntry.Kind.BAN ? "player_bans" : "player_mutes";
        // El motivo editable es interno. En registros previos se conserva el texto original del servidor.
        String assignment = selected.kind() == HistoryEntry.Kind.BAN
                ? "runtime_reason = COALESCE(runtime_reason, reason), reason = ?" : "reason = ?";
        if (revoke && selected.kind() == HistoryEntry.Kind.MUTE) {
            assignment = "active = 0, unmuted_by = ?, unmute_reason = ?, unmuted_at = ?";
        }
        if (revoke && selected.kind() == HistoryEntry.Kind.BAN) {
            assignment = "active = 0, unbanned_by = ?, unban_reason = ?, unbanned_at = ?";
        }
        connection.setAutoCommit(false);
        try {
            int changed;
            try (var st = connection.prepareStatement("UPDATE " + table + " SET " + assignment
                    + " WHERE id = ? AND target_uuid = ? AND active = 1 AND reason = ? AND runtime_created = ?")) {
                int p = 1;
                if (revoke) { st.setString(p++, staffName); st.setString(p++, reason); st.setLong(p++, System.currentTimeMillis()); }
                else st.setString(p++, reason);
                st.setLong(p++, selected.id()); st.setString(p++, selected.targetUuid());
                st.setString(p++, selected.reason()); st.setLong(p, selected.runtimeCreated());
                changed = st.executeUpdate();
            }
            if (changed == 1) {
                try (var st = connection.prepareStatement("INSERT INTO staff_actions"
                        + " (staff_uuid, target_uuid, action_type, detail, created_at) VALUES (?, ?, ?, ?, ?)")) {
                    st.setString(1, staffUuid); st.setString(2, selected.targetUuid());
                    st.setString(3, "HISTORY_" + (revoke ? "REVOKE_" : "EDIT_") + selected.kind());
                    st.setString(4, "#" + selected.id() + " | Antes: " + selected.reason() + " | Nuevo: " + reason);
                    st.setLong(5, System.currentTimeMillis()); st.executeUpdate();
                }
            }
            connection.commit(); return changed == 1;
        } catch (SQLException error) { connection.rollback(); throw error; }
        finally { connection.setAutoCommit(true); }
    }

    private static void bindTarget(PreparedStatement st, String uuid) throws SQLException {
        for (int i = 1; i <= 4; i++) st.setString(i, uuid);
    }
    private static void bind(PreparedStatement st, String uuid, HistoryEntry.Kind kind, String reason) throws SQLException {
        bindTarget(st, uuid); st.setString(5, kind == null ? null : kind.name());
        st.setString(6, kind == null ? null : kind.name()); st.setString(7, reason); st.setString(8, reason);
    }
    private static HistoryEntry read(ResultSet rs) throws SQLException {
        return new HistoryEntry(rs.getLong("id"), HistoryEntry.Kind.valueOf(rs.getString("kind")),
                rs.getString("target_uuid"), rs.getString("target_name"), rs.getString("staff_name"),
                rs.getString("reason"), rs.getString("duration"), rs.getLong("created_at"), rs.getBoolean("active"),
                rs.getString("lifted_by"), rs.getString("lift_reason"), rs.getLong("lifted_at"),
                rs.getString("ban_kind"), rs.getString("ban_key"), rs.getLong("runtime_created"), rs.getLong("expires_at"), rs.getString("runtime_source"), rs.getString("runtime_reason"));
    }
}
