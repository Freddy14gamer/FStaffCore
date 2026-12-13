package com.freddyold.fstaffcore.storage;

import java.sql.*;
import java.util.*;

/** Todas las operaciones usan la conexión del trabajador SQLite, nunca el hilo del juego. */
public final class ReportRepository {
    private ReportRepository() {}
    public static final int DUPLICATE = -2, FULL = -3, CAP = 5, SIZE = 28;
    public enum State {
        PENDING(0), RESOLVED(1), DISMISSED(2);
        final int value;
        State(int value) { this.value=value; }
        public State next() { return values()[(ordinal()+1)%values().length]; }
    }
    public record Ticket(int id,String author,String targetId,String target,String reason,long created,
                         String reviewer,State state) {}
    public record Page(List<Ticket> tickets,int number,int pages,int total) {}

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

    public static Page page(Connection db,State state,boolean oldest,String filter,int requested) throws SQLException {
        String where = " FROM player_reports WHERE resolved=? AND (instr(lower(target_name),lower(?))>0"
                + " OR instr(lower(reporter_name),lower(?))>0 OR CAST(id AS TEXT)=?)";
        int total;
        try (var st=db.prepareStatement("SELECT COUNT(*)"+where)) {
            bind(st,state,filter);
            try (var rs=st.executeQuery()) { total=rs.next() ? rs.getInt(1) : 0; }
        }
        int pages=(int)Math.max(1L,(total+(long)SIZE-1)/SIZE);
        int page=Math.max(0,Math.min(requested,pages-1));
        var rows=new ArrayList<Ticket>();
        String direction=oldest ? " ASC" : " DESC";
        try (var st=db.prepareStatement("SELECT id,reporter_name,target_uuid,target_name,reason,created_at,resolved_by"
                +where+" ORDER BY created_at"+direction+", id"+direction+" LIMIT ? OFFSET ?")) {
            bind(st,state,filter);
            st.setInt(5,SIZE); st.setInt(6,page*SIZE);
            try (var rs=st.executeQuery()) {
                while (rs.next()) rows.add(new Ticket(rs.getInt(1),rs.getString(2),rs.getString(3),
                        rs.getString(4),rs.getString(5),rs.getLong(6),rs.getString(7),state));
            }
        }
        return new Page(List.copyOf(rows),page,pages,total);
    }

    private static void bind(PreparedStatement st,State state,String filter) throws SQLException {
        st.setInt(1,state.value);
        for (int i=2;i<=4;i++) st.setString(i,filter);
    }

    public static boolean decide(Connection db,int id,String name,State state) throws SQLException {
        if (state==State.PENDING || id<=0 || name==null || name.isBlank()) return false;
        try (var st=db.prepareStatement("UPDATE player_reports SET resolved=?, resolved_by=? WHERE id=? AND resolved=0")) {
            st.setInt(1,state.value); st.setString(2,name); st.setInt(3,id);
            return st.executeUpdate()==1;
        }
    }
}
