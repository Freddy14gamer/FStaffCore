package com.freddyold.fstaffcore.storage;

import java.sql.*;
import java.util.*;

/** Todas las operaciones usan la conexión del trabajador SQLite, nunca el hilo del juego. */
public final class ReportRepository {
    private ReportRepository() {}
    public static final int DUPLICATE = -2, FULL = -3, CAP = 5, SIZE = 28;
    public static final int BOOKMARK_LIMIT = 50;
    public enum State {
        PENDING(0), RESOLVED(1), DISMISSED(2);
        final int value;
        State(int value) { this.value=value; }
        public State next() { return values()[(ordinal()+1)%values().length]; }
    }
    public record Ticket(int id,String author,String targetId,String target,String reason,long created,
                         String reviewer,State state) {}
    public record Page(List<Ticket> tickets,int number,int pages,int total) {}

    public record Receipt(int id, String target, State state) {}
    public record Summary(int pending, int resolved, int dismissed, long oldest) {}

    public static List<Receipt> receipts(Connection db, String author, int id) throws SQLException {
        String sql = "SELECT id,target_name,resolved FROM player_reports WHERE reporter_uuid=?"
                + (id > 0 ? " AND id=?" : "") + " ORDER BY id DESC LIMIT 10";
        var rows = new ArrayList<Receipt>();
        try (var st = db.prepareStatement(sql)) {
            st.setString(1,author);
            if (id > 0) st.setInt(2,id);
            try (var rs = st.executeQuery()) {
                while (rs.next()) {
                    State state = switch(rs.getInt(3)) {
                        case 0 -> State.PENDING;
                        case 1 -> State.RESOLVED;
                        case 2 -> State.DISMISSED;
                        default -> throw new SQLException("Invalid report state");
                    };
                    rows.add(new Receipt(rs.getInt(1),rs.getString(2),state));
                }
            }
        }
        return List.copyOf(rows);
    }

    public static Summary summary(Connection db) throws SQLException {
        String sql = """
            SELECT count(CASE WHEN resolved=0 THEN 1 END),count(CASE WHEN resolved=1 THEN 1 END),
                   count(CASE WHEN resolved=2 THEN 1 END),min(CASE WHEN resolved=0 THEN created_at END)
            FROM player_reports
            """;
        try (var st=db.createStatement(); var row=st.executeQuery(sql)) {
            row.next();
            return new Summary(row.getInt(1),row.getInt(2),row.getInt(3),row.getLong(4));
        }
    }

    static int submit(Connection db,String authorId,String author,String targetId,String target,String reason,long time)
            throws SQLException {
        if (authorId==null || targetId==null || authorId.equals(targetId) || reason==null
                || reason.isBlank() || reason.length()>256) return -1;
        // Comprobar ambas restricciones dentro del INSERT evita dos altas por el mismo par.
        String sql = """
                INSERT INTO player_reports(reporter_uuid, reporter_name, target_uuid, target_name, reason, created_at)
                SELECT ?,?,?,?,?,?
                WHERE NOT EXISTS(SELECT 1 FROM player_reports WHERE reporter_uuid=? AND target_uuid=? AND resolved=0)
                  AND (SELECT COUNT(*) FROM player_reports WHERE reporter_uuid=? AND resolved=0) < ?
                """;
        try (var st=db.prepareStatement(sql,Statement.RETURN_GENERATED_KEYS)) {
            st.setString(1,authorId); st.setString(2,author);
            st.setString(3,targetId); st.setString(4,target);
            st.setString(5,reason); st.setLong(6,time);
            st.setString(7,authorId); st.setString(8,targetId);
            st.setString(9,authorId); st.setInt(10,CAP);
            if (st.executeUpdate()==1) {
                try (var keys=st.getGeneratedKeys()) { return keys.next() ? keys.getInt(1) : -1; }
            }
        }
        try (var st=db.prepareStatement("SELECT 1 FROM player_reports WHERE reporter_uuid=? AND target_uuid=? AND resolved=0")) {
            st.setString(1,authorId); st.setString(2,targetId);
            try (var rs=st.executeQuery()) { return rs.next() ? DUPLICATE : FULL; }
        }
    }

    /** Flat, bounded list used by /fs reports; unlike page(), does not apply the GUI page size. */
    static List<StorageManager.ReportRow> pending(Connection db, int limit) throws SQLException {
        String sql = """
                SELECT id, reporter_name, target_name, reason, created_at
                FROM player_reports WHERE resolved = 0 ORDER BY created_at DESC LIMIT ?
                """;
        var reports = new ArrayList<StorageManager.ReportRow>();
        try (var statement = db.prepareStatement(sql)) {
            statement.setInt(1, limit);
            try (var rows = statement.executeQuery()) {
                while (rows.next()) {
                    reports.add(new StorageManager.ReportRow(rows.getInt("id"), rows.getString("reporter_name"),
                            rows.getString("target_name"), rows.getString("reason"), rows.getLong("created_at")));
                }
            }
        }
        return reports;
    }

    public static Page page(Connection db,State state,boolean oldest,String filter,int requested) throws SQLException {
        return page(db,state,oldest,filter,requested,0,null);
    }

    /** Optional inclusive age cutoff and a bounded, caller-owned set of report IDs. */
    public static Page page(Connection db, State state, boolean oldest, String filter, int requested,
                            long createdSince, Set<Integer> bookmarkedIds) throws SQLException {
        return page(db, state, oldest, filter, requested, createdSince, bookmarkedIds, null);
    }

    public static Page page(Connection db, State state, boolean oldest, String filter, int requested,
                            long createdSince, Set<Integer> bookmarkedIds, String targetUuid) throws SQLException {
        if (bookmarkedIds != null && bookmarkedIds.isEmpty()) return new Page(List.of(),0,1,0);
        if (bookmarkedIds != null && bookmarkedIds.size()>BOOKMARK_LIMIT)
            throw new IllegalArgumentException("Too many inbox bookmarks");
        String where = " FROM player_reports WHERE resolved=? AND (instr(lower(target_name),lower(?))>0"
                + " OR instr(lower(reporter_name),lower(?))>0 OR CAST(id AS TEXT)=?)";
        if (createdSince>0) where += " AND created_at>=?";
        if (targetUuid!=null) where += " AND target_uuid=?";
        if (bookmarkedIds!=null) where += " AND id IN (" + String.join(",",Collections.nCopies(bookmarkedIds.size(),"?")) + ")";
        int total;
        try (var st=db.prepareStatement("SELECT COUNT(*)"+where)) {
            bind(st,state,filter,createdSince,bookmarkedIds,targetUuid);
            try (var rs=st.executeQuery()) { total=rs.next() ? rs.getInt(1) : 0; }
        }
        int pages=(int)Math.max(1L,(total+(long)SIZE-1)/SIZE);
        int page=Math.max(0,Math.min(requested,pages-1));
        var rows=new ArrayList<Ticket>();
        String direction=oldest ? " ASC" : " DESC";
        try (var st=db.prepareStatement("SELECT id,reporter_name,target_uuid,target_name,reason,created_at,resolved_by"
                +where+" ORDER BY created_at"+direction+", id"+direction+" LIMIT ? OFFSET ?")) {
            int next=bind(st,state,filter,createdSince,bookmarkedIds,targetUuid);
            st.setInt(next,SIZE); st.setLong(next+1,(long)page*SIZE);
            try (var rs=st.executeQuery()) {
                while (rs.next()) rows.add(new Ticket(rs.getInt(1),rs.getString(2),rs.getString(3),
                        rs.getString(4),rs.getString(5),rs.getLong(6),rs.getString(7),state));
            }
        }
        return new Page(List.copyOf(rows),page,pages,total);
    }

    private static int bind(PreparedStatement st, State state, String filter, long createdSince,
                            Set<Integer> bookmarkedIds, String targetUuid) throws SQLException {
        st.setInt(1,state.value);
        for (int i=2;i<=4;i++) st.setString(i,filter);
        int next=5;
        if (createdSince>0) st.setLong(next++,createdSince);
        if (targetUuid!=null) st.setString(next++,targetUuid);
        if (bookmarkedIds!=null) for (int id : bookmarkedIds) st.setInt(next++,id);
        return next;
    }

    static String owner(Connection db, int id) throws SQLException {
        try (var st=db.prepareStatement("SELECT reporter_uuid FROM player_reports WHERE id=?")) {
            st.setInt(1,id);
            try (var rs=st.executeQuery()) { return rs.next() ? rs.getString(1) : null; }
        }
    }

    public static boolean decide(Connection db,int id,String name,State state) throws SQLException {
        if (state==State.PENDING || id<=0 || name==null || name.isBlank()) return false;
        try (var st=db.prepareStatement("UPDATE player_reports SET resolved=?, resolved_by=? WHERE id=? AND resolved=0")) {
            st.setInt(1,state.value); st.setString(2,name); st.setInt(3,id);
            return st.executeUpdate()==1;
        }
    }
}
