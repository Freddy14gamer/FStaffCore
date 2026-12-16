package com.freddyold.fstaffcore.storage;

import com.freddyold.fstaffcore.storage.ReportRepository.Receipt;
import com.freddyold.fstaffcore.storage.ReportRepository.State;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Player-facing receipts: every query requires an exact reporter UUID. */
public final class OwnReportRepository {
    private static final int PAGE_SIZE = 10;
    public static final int MAX_PAGE = 1_000;

    private OwnReportRepository() {}

    public record Page(List<Receipt> rows, boolean hasNext) {}
    public record Detail(Receipt receipt, long createdAt) {}
    public record Counts(long pending, long resolved, long dismissed) {}

    static Page page(Connection db, String reporter, State state, int page) throws SQLException {
        if (page < 1 || page > MAX_PAGE) throw new IllegalArgumentException("Invalid receipt page");
        String sql = "SELECT id,target_name,resolved FROM player_reports WHERE reporter_uuid=?"
                + (state == null ? "" : " AND resolved=?")
                + " ORDER BY id DESC LIMIT ? OFFSET ?";
        List<Receipt> receipts = new ArrayList<>(PAGE_SIZE);
        try (var st = db.prepareStatement(sql)) {
            int param = 1;
            st.setString(param++, reporter);
            if (state != null) st.setInt(param++, state.value);
            st.setInt(param++, page == MAX_PAGE ? PAGE_SIZE : PAGE_SIZE + 1);
            st.setInt(param, (page - 1) * PAGE_SIZE);
            try (var rows = st.executeQuery()) {
                while (receipts.size() < PAGE_SIZE && rows.next()) receipts.add(receipt(rows));
                return new Page(List.copyOf(receipts), receipts.size() == PAGE_SIZE && rows.next());
            }
        }
    }

    static Optional<Detail> detail(Connection db, String reporter, int id) throws SQLException {
        try (var st = db.prepareStatement("""
                SELECT id,target_name,resolved,created_at FROM player_reports WHERE reporter_uuid=? AND id=?
                """)) {
            st.setString(1, reporter);
            st.setInt(2, id);
            try (var rows = st.executeQuery()) {
                return rows.next() ? Optional.of(new Detail(receipt(rows), rows.getLong(4))) : Optional.empty();
            }
        }
    }

    static Counts summary(Connection db, String reporter) throws SQLException {
        try (var st = db.prepareStatement("""
                SELECT count(CASE WHEN resolved=0 THEN 1 END), count(CASE WHEN resolved=1 THEN 1 END),
                       count(CASE WHEN resolved=2 THEN 1 END)
                FROM player_reports WHERE reporter_uuid=?
                """)) {
            st.setString(1, reporter);
            try (var row = st.executeQuery()) {
                row.next();
                return new Counts(row.getLong(1), row.getLong(2), row.getLong(3));
            }
        }
    }

    private static Receipt receipt(ResultSet row) throws SQLException {
        State state = switch (row.getInt(3)) {
            case 0 -> State.PENDING;
            case 1 -> State.RESOLVED;
            case 2 -> State.DISMISSED;
            default -> throw new SQLException("Invalid report state");
        };
        return new Receipt(row.getInt(1), row.getString(2), state);
    }
}
