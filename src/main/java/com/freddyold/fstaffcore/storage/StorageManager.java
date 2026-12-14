package com.freddyold.fstaffcore.storage;

import com.freddyold.fstaffcore.FStaffCore;
import org.bukkit.Bukkit;

import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.logging.Level;

/**
 * Persists FStaff session/action history so it survives restarts and can
 * back /fs logs, /fs history and the supervision commands. Uses local
 * SQLite by default (bundled with the JDK's JDBC driver setup here is left
 * as a config toggle so servers can switch to MySQL later without changing
 * the calling code elsewhere).
 */
public class StorageManager {

    private final FStaffCore plugin;
    private final DatabaseWorker worker;
    private Connection connection;
    private volatile boolean ready;
    private final Map<Long, EasterEggClaim> pendingEasterEggClaims = new java.util.concurrent.ConcurrentHashMap<>();
    public record EasterEggClaim(long rowId, String easterEggId, String playerUuid, String playerIp) { }

    public StorageManager(FStaffCore plugin) {
        this.plugin = plugin;
        this.worker = new DatabaseWorker(plugin.getLogger());
        connect();
        createTables();
    }

    private void connect() {
        try {
            File dbFile = new File(plugin.getDataFolder(), "fstaffcore.db");
            connection = DriverManager.getConnection("jdbc:sqlite:" + dbFile.getAbsolutePath());
            try (Statement statement = connection.createStatement()) {
                statement.execute("PRAGMA busy_timeout = 5000");
            }
        } catch (SQLException e) {
            plugin.getLogger().log(Level.SEVERE, "No se pudo conectar a la base de datos local.", e);
        }
    }

    private void createTables() {
        if (connection == null) {
            return;
        }
        try {
            initializeSchema(connection);
            ready = true;
        } catch (SQLException e) {
            plugin.getLogger().log(Level.SEVERE, "No se pudieron crear las tablas de FStaffCore.", e);
        }
    }

    static void initializeSchema(Connection connection) throws SQLException {
        String sessions = """
                CREATE TABLE IF NOT EXISTS staff_sessions (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    staff_uuid TEXT NOT NULL,
                    started_at INTEGER NOT NULL,
                    ended_at INTEGER
                );
                """;
        String actions = """
                CREATE TABLE IF NOT EXISTS staff_actions (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    staff_uuid TEXT NOT NULL,
                    target_uuid TEXT,
                    action_type TEXT NOT NULL,
                    detail TEXT,
                    created_at INTEGER NOT NULL
                );
                """;
        String notes = """
                CREATE TABLE IF NOT EXISTS player_notes (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    author_uuid TEXT NOT NULL,
                    target_uuid TEXT NOT NULL,
                    note TEXT NOT NULL,
                    created_at INTEGER NOT NULL
                );
                """;
        String snapshots = """
                CREATE TABLE IF NOT EXISTS freeze_snapshots (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    staff_uuid TEXT NOT NULL,
                    target_uuid TEXT NOT NULL,
                    location_text TEXT,
                    inventory_text TEXT,
                    created_at INTEGER NOT NULL
                );
                """;
        String easterEggTriggers = """
                CREATE TABLE IF NOT EXISTS easter_egg_triggers (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    easter_egg_id TEXT NOT NULL,
                    player_uuid TEXT NOT NULL,
                    player_ip TEXT,
                    triggered_at INTEGER NOT NULL
                );
                """;
        String reports = """
                CREATE TABLE IF NOT EXISTS player_reports (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    reporter_uuid TEXT NOT NULL,
                    reporter_name TEXT NOT NULL,
                    target_uuid TEXT NOT NULL,
                    target_name TEXT NOT NULL,
                    reason TEXT NOT NULL,
                    created_at INTEGER NOT NULL,
                    resolved INTEGER NOT NULL DEFAULT 0,
                    resolved_by TEXT
                );
                """;
        String bans = """
                CREATE TABLE IF NOT EXISTS player_bans (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    target_uuid TEXT NOT NULL,
                    target_name TEXT NOT NULL,
                    staff_uuid TEXT NOT NULL,
                    staff_name TEXT NOT NULL,
                    reason TEXT NOT NULL,
                    duration_label TEXT,
                    banned_at INTEGER NOT NULL,
                    active INTEGER NOT NULL DEFAULT 1,
                    unbanned_by TEXT,
                    unban_reason TEXT,
                    unbanned_at INTEGER
                );
                """;
        String mutes = """
                CREATE TABLE IF NOT EXISTS player_mutes (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    target_uuid TEXT NOT NULL,
                    target_name TEXT NOT NULL,
                    staff_uuid TEXT NOT NULL,
                    staff_name TEXT NOT NULL,
                    reason TEXT NOT NULL,
                    duration_label TEXT,
                    muted_at INTEGER NOT NULL,
                    active INTEGER NOT NULL DEFAULT 1,
                    unmuted_by TEXT,
                    unmute_reason TEXT,
                    unmuted_at INTEGER
                );
                """;
        String playerIps = """
                CREATE TABLE IF NOT EXISTS player_ips (
                    player_uuid TEXT NOT NULL,
                    player_name TEXT NOT NULL,
                    ip TEXT NOT NULL,
                    first_seen INTEGER NOT NULL,
                    last_seen INTEGER NOT NULL,
                    PRIMARY KEY (player_uuid, ip)
                );
                """;
        try (Statement statement = connection.createStatement()) {
            statement.execute(sessions);
            statement.execute(actions);
            statement.execute(notes);
            statement.execute(snapshots);
            statement.execute(easterEggTriggers);
            statement.execute(reports);
            statement.execute(bans);
            statement.execute(mutes);
            statement.execute(playerIps);
            migrateColumn(statement, "player_bans", "ban_kind", "TEXT");
            migrateColumn(statement, "player_bans", "ban_key", "TEXT");
            migrateColumn(statement, "player_bans", "runtime_source", "TEXT");
            migrateColumn(statement, "player_bans", "runtime_reason", "TEXT");
            for (String table : new String[]{"player_bans", "player_mutes"}) {
                migrateColumn(statement, table, "runtime_created", "INTEGER NOT NULL DEFAULT 0");
                migrateColumn(statement, table, "expires_at", "INTEGER NOT NULL DEFAULT 0");
            }
            // Estos indices evitan recorrer todo el historial al abrir los paneles.
            for (String index : new String[]{
                    "CREATE INDEX IF NOT EXISTS idx_actions_target_type_time ON staff_actions(target_uuid, action_type, created_at DESC)",
                    "CREATE INDEX IF NOT EXISTS idx_actions_staff_time ON staff_actions(staff_uuid, created_at DESC)",
                    "CREATE INDEX IF NOT EXISTS idx_actions_time ON staff_actions(created_at DESC)",
                    "CREATE INDEX IF NOT EXISTS idx_sessions_staff ON staff_sessions(staff_uuid)",
                    "CREATE INDEX IF NOT EXISTS idx_sessions_time ON staff_sessions(started_at)",
                    "CREATE INDEX IF NOT EXISTS idx_notes_target_time ON player_notes(target_uuid, created_at DESC)",
                    "CREATE INDEX IF NOT EXISTS idx_snapshots_target_time ON freeze_snapshots(target_uuid, created_at DESC)",
                    "CREATE INDEX IF NOT EXISTS idx_bans_target_active_time ON player_bans(target_uuid, active, banned_at DESC)",
                    "CREATE INDEX IF NOT EXISTS idx_bans_target_time ON player_bans(target_uuid, banned_at DESC)",
                    "CREATE INDEX IF NOT EXISTS idx_mutes_target_active_time ON player_mutes(target_uuid, active, muted_at DESC)",
                    "CREATE INDEX IF NOT EXISTS idx_mutes_target_time ON player_mutes(target_uuid, muted_at DESC)",
                    "CREATE INDEX IF NOT EXISTS idx_ips_address ON player_ips(ip)",
                    "CREATE INDEX IF NOT EXISTS idx_reports_by_source ON player_reports(reporter_uuid, resolved, target_uuid)",
                    "CREATE INDEX IF NOT EXISTS idx_reports_resolved_time ON player_reports(resolved, created_at DESC)",
                    "CREATE INDEX IF NOT EXISTS idx_egg_player ON easter_egg_triggers(easter_egg_id, player_uuid)",
                    "CREATE INDEX IF NOT EXISTS idx_egg_ip ON easter_egg_triggers(easter_egg_id, player_ip)"
            }) {
                statement.execute(index);
            }
        }
    }

    /** No iniciamos los comandos si la conexion o la migracion fallaron. */
    public boolean isReady() { return ready; }

    static void migrateColumn(Statement statement, String table, String column, String type) throws SQLException {
        try (var rows = statement.executeQuery("PRAGMA table_info(" + table + ")")) {
            while (rows.next()) if (column.equals(rows.getString("name"))) return;
        }
        statement.execute("ALTER TABLE " + table + " ADD COLUMN " + column + " " + type);
    }

    public void queryHistoryPage(String uuid, HistoryEntry.Kind kind, String reason, int page, int reasonPage, boolean includeReasons,
                                 Consumer<HistoryRepository.Page> callback) {
        worker.execute(() -> {
            HistoryRepository.Page result = null;
            try {
                if (connection != null) result = HistoryRepository.page(connection, uuid, kind, reason, page, reasonPage, includeReasons);
            } catch (SQLException error) { plugin.getLogger().log(Level.WARNING, "No se pudo cargar el historial.", error); }
            var loaded = result;
            onMainThread(() -> callback.accept(loaded));
        });
    }

    public void queryCurrentHistoryEntry(HistoryEntry selected, Consumer<HistoryEntry> callback) {
        worker.execute(() -> {
            HistoryEntry result = null;
            try { if (connection != null) result = HistoryRepository.current(connection, selected); }
            catch (SQLException error) { plugin.getLogger().log(Level.WARNING, "No se pudo verificar la sancion.", error); }
            var loaded = result;
            onMainThread(() -> callback.accept(loaded));
        });
    }

    public void changeHistoryEntry(HistoryEntry entry, String staffUuid, String staffName, String reason,
                                   boolean revoke, Consumer<Boolean> callback) {
        worker.execute(() -> {
            boolean result = false;
            try {
                if (connection != null) result = HistoryRepository.change(connection, entry, staffUuid, staffName, reason, revoke);
            } catch (SQLException error) { plugin.getLogger().log(Level.SEVERE, "No se pudo guardar la accion del historial.", error); }
            boolean saved = result;
            onMainThread(() -> callback.accept(saved));
        });
    }

    public void logTrackedSanction(boolean ban, String targetUuid, String targetName, String staffUuid,
                                   String staffName, String reason, String duration, String banKind, String banKey,
                                   long runtimeCreated, long expiresAt, String runtimeSource) {
        logTrackedSanction(ban, targetUuid, targetName, staffUuid, staffName, reason, duration, banKind,
                banKey, runtimeCreated, expiresAt, runtimeSource, null);
    }

    public void logTrackedSanction(boolean ban, String targetUuid, String targetName, String staffUuid,
                                   String staffName, String reason, String duration, String banKind, String banKey,
                                   long runtimeCreated, long expiresAt, String runtimeSource, String runtimeReason) {
        long createdAt = System.currentTimeMillis();
        worker.execute(() -> {
            if (connection == null) return;
            try {
                HistoryRepository.insert(connection, new HistoryEntry(0, ban ? HistoryEntry.Kind.BAN : HistoryEntry.Kind.MUTE,
                        targetUuid, targetName, staffName, reason, duration, createdAt, true, null, null, 0,
                        banKind, banKey, runtimeCreated, expiresAt, runtimeSource, runtimeReason), staffUuid);
            } catch (SQLException error) { plugin.getLogger().log(Level.SEVERE, "No se pudo guardar la sancion.", error); }
        });
    }

    /**
     * Fire-and-forget insert, always run off the main thread since this is
     * called from hot paths like freeze/ban/analyzer.
     */
    public void logAction(String staffUuid, String targetUuid, String actionType, String detail) {
        worker.execute(() -> {
            if (connection == null) {
                return;
            }
            String sql = "INSERT INTO staff_actions (staff_uuid, target_uuid, action_type, detail, created_at) VALUES (?, ?, ?, ?, ?)";
            try (var statement = connection.prepareStatement(sql)) {
                statement.setString(1, staffUuid);
                statement.setString(2, targetUuid);
                statement.setString(3, actionType);
                statement.setString(4, detail);
                statement.setLong(5, System.currentTimeMillis());
                statement.executeUpdate();
            } catch (SQLException e) {
                plugin.getLogger().log(Level.WARNING, "No se pudo guardar la accion en el log.", e);
            }
        });
    }

    /** Records one completed staff-mode session (both timestamps known already). */
    public void logSessionComplete(String staffUuid, long startedAt, long endedAt) {
        worker.execute(() -> {
            if (connection == null) {
                return;
            }
            String sql = "INSERT INTO staff_sessions (staff_uuid, started_at, ended_at) VALUES (?, ?, ?)";
            try (var statement = connection.prepareStatement(sql)) {
                statement.setString(1, staffUuid);
                statement.setLong(2, startedAt);
                statement.setLong(3, endedAt);
                statement.executeUpdate();
            } catch (SQLException e) {
                plugin.getLogger().log(Level.WARNING, "No se pudo guardar la sesion en el log.", e);
            }
        });
    }

    /**
     * Summary used by /fs staffstats <staff>: action counts by type plus
     * total sessions and total time in staff mode. Runs the query async and
     * hands the result back on the main thread, since it's only used to
     * build a chat message (never called from a hot path).
     */
    public void queryStaffSummary(String staffUuid, Consumer<StaffSummary> callback) {
        worker.execute(() -> {
            Map<String, Integer> byType = new LinkedHashMap<>();
            int totalSessions = 0;
            long totalDurationMillis = 0;

            if (connection != null) {
                String actionsSql = "SELECT action_type, COUNT(*) AS cnt FROM staff_actions WHERE staff_uuid = ? GROUP BY action_type";
                try (var statement = connection.prepareStatement(actionsSql)) {
                    statement.setString(1, staffUuid);
                    try (var results = statement.executeQuery()) {
                        while (results.next()) {
                            byType.put(results.getString("action_type"), results.getInt("cnt"));
                        }
                    }
                } catch (SQLException e) {
                    plugin.getLogger().log(Level.WARNING, "No se pudo consultar acciones de staff.", e);
                }

                String sessionsSql = "SELECT COUNT(*) AS cnt, SUM(ended_at - started_at) AS total_ms FROM staff_sessions WHERE staff_uuid = ?";
                try (var statement = connection.prepareStatement(sessionsSql)) {
                    statement.setString(1, staffUuid);
                    try (var results = statement.executeQuery()) {
                        if (results.next()) {
                            totalSessions = results.getInt("cnt");
                            totalDurationMillis = results.getLong("total_ms");
                        }
                    }
                } catch (SQLException e) {
                    plugin.getLogger().log(Level.WARNING, "No se pudo consultar sesiones de staff.", e);
                }
            }

            StaffSummary summary = new StaffSummary(byType, totalSessions, totalDurationMillis);
            onMainThread(() -> callback.accept(summary));
        });
    }

    /** Top staff by total logged actions, for /fs staffstats (sin argumento). */
    public void queryRanking(int limit, Consumer<List<RankingRow>> callback) {
        worker.execute(() -> {
            List<RankingRow> rows = new java.util.ArrayList<>();
            if (connection != null) {
                String sql = "SELECT staff_uuid, COUNT(*) AS cnt FROM staff_actions GROUP BY staff_uuid ORDER BY cnt DESC LIMIT ?";
                try (var statement = connection.prepareStatement(sql)) {
                    statement.setInt(1, limit);
                    try (var results = statement.executeQuery()) {
                        while (results.next()) {
                            rows.add(new RankingRow(results.getString("staff_uuid"), results.getInt("cnt")));
                        }
                    }
                } catch (SQLException e) {
                    plugin.getLogger().log(Level.WARNING, "No se pudo consultar el ranking de staff.", e);
                }
            }
            onMainThread(() -> callback.accept(rows));
        });
    }

    /** Action counts by type, plus session count/total duration, for one staff member. */
    public record StaffSummary(Map<String, Integer> actionsByType, int totalSessions, long totalDurationMillis) {
    }

    /** One row of the ranking query: a staff UUID string and their action count. */
    public record RankingRow(String staffUuid, int actionCount) {
    }

    /** Sessions that started since midnight (server time), for the daily-activity placeholders. */
    public void querySessionsToday(Consumer<Integer> callback) {
        queryCountSince("staff_sessions", "started_at", callback);
    }

    /** Sanction-type actions logged since midnight (server time). */
    public void querySanctionsToday(Consumer<Integer> callback) {
        worker.execute(() -> {
            int count = 0;
            if (connection != null) {
                String sql = "SELECT COUNT(*) AS cnt FROM staff_actions WHERE action_type LIKE 'SANCTION_%' AND created_at >= ?";
                try (var statement = connection.prepareStatement(sql)) {
                    statement.setLong(1, startOfTodayMillis());
                    try (var results = statement.executeQuery()) {
                        if (results.next()) {
                            count = results.getInt("cnt");
                        }
                    }
                } catch (SQLException e) {
                    plugin.getLogger().log(Level.WARNING, "No se pudo consultar sanciones de hoy.", e);
                }
            }
            int finalCount = count;
            onMainThread(() -> callback.accept(finalCount));
        });
    }

    private void queryCountSince(String table, String timestampColumn, Consumer<Integer> callback) {
        worker.execute(() -> {
            int count = 0;
            if (connection != null) {
                String sql = "SELECT COUNT(*) AS cnt FROM " + table + " WHERE " + timestampColumn + " >= ?";
                try (var statement = connection.prepareStatement(sql)) {
                    statement.setLong(1, startOfTodayMillis());
                    try (var results = statement.executeQuery()) {
                        if (results.next()) {
                            count = results.getInt("cnt");
                        }
                    }
                } catch (SQLException e) {
                    plugin.getLogger().log(Level.WARNING, "No se pudo consultar actividad de hoy.", e);
                }
            }
            int finalCount = count;
            onMainThread(() -> callback.accept(finalCount));
        });
    }

    private long startOfTodayMillis() {
        return java.time.LocalDate.now().atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli();
    }

    /** Saves an informal note about a player - the player_notes table this plugin has had since the start. */
    public void logNote(String authorUuid, String targetUuid, String note) {
        worker.execute(() -> {
            if (connection == null) {
                return;
            }
            String sql = "INSERT INTO player_notes (author_uuid, target_uuid, note, created_at) VALUES (?, ?, ?, ?)";
            try (var statement = connection.prepareStatement(sql)) {
                statement.setString(1, authorUuid);
                statement.setString(2, targetUuid);
                statement.setString(3, note);
                statement.setLong(4, System.currentTimeMillis());
                statement.executeUpdate();
            } catch (SQLException e) {
                plugin.getLogger().log(Level.WARNING, "No se pudo guardar la nota.", e);
            }
        });
    }

    /** Most recent notes about a player, newest first. */
    public void queryNotes(String targetUuid, Consumer<List<NoteRow>> callback) {
        worker.execute(() -> {
            List<NoteRow> notes = new java.util.ArrayList<>();
            if (connection != null) {
                String sql = "SELECT author_uuid, note, created_at FROM player_notes WHERE target_uuid = ? ORDER BY created_at DESC LIMIT 10";
                try (var statement = connection.prepareStatement(sql)) {
                    statement.setString(1, targetUuid);
                    try (var results = statement.executeQuery()) {
                        while (results.next()) {
                            notes.add(new NoteRow(results.getString("author_uuid"), results.getString("note"), results.getLong("created_at")));
                        }
                    }
                } catch (SQLException e) {
                    plugin.getLogger().log(Level.WARNING, "No se pudieron consultar las notas.", e);
                }
            }
            onMainThread(() -> callback.accept(notes));
        });
    }

    /** Historial completo de notas para la pantalla detallada, de mas nueva a mas antigua. */
    public void queryNoteHistory(String targetUuid, Consumer<List<NoteRow>> callback) {
        worker.execute(() -> {
            List<NoteRow> notes = new java.util.ArrayList<>();
            if (connection != null) {
                String sql = "SELECT author_uuid, note, created_at FROM player_notes WHERE target_uuid = ? ORDER BY created_at DESC";
                try (var statement = connection.prepareStatement(sql)) {
                    statement.setString(1, targetUuid);
                    try (var results = statement.executeQuery()) {
                        while (results.next()) {
                            notes.add(new NoteRow(results.getString("author_uuid"), results.getString("note"), results.getLong("created_at")));
                        }
                    }
                } catch (SQLException e) {
                    plugin.getLogger().log(Level.WARNING, "No se pudo consultar el historial de notas.", e);
                }
            }
            onMainThread(() -> callback.accept(notes));
        });
    }

    /** One note: who wrote it, what it says, and when. */
    public record NoteRow(String authorUuid, String note, long createdAt) {
    }

    /** Saves a freeze-time snapshot: where the target was and what they were carrying. */
    public void logFreezeSnapshot(String staffUuid, String targetUuid, String locationText, String inventoryText) {
        worker.execute(() -> {
            if (connection == null) {
                return;
            }
            String sql = "INSERT INTO freeze_snapshots (staff_uuid, target_uuid, location_text, inventory_text, created_at) VALUES (?, ?, ?, ?, ?)";
            try (var statement = connection.prepareStatement(sql)) {
                statement.setString(1, staffUuid);
                statement.setString(2, targetUuid);
                statement.setString(3, locationText);
                statement.setString(4, inventoryText);
                statement.setLong(5, System.currentTimeMillis());
                statement.executeUpdate();
            } catch (SQLException e) {
                plugin.getLogger().log(Level.WARNING, "No se pudo guardar el snapshot de freeze.", e);
            }
        });
    }

    /** Most recent freeze snapshot for a player, or null if there isn't one. */
    public void queryLatestSnapshot(String targetUuid, Consumer<SnapshotRow> callback) {
        worker.execute(() -> {
            SnapshotRow snapshot = null;
            if (connection != null) {
                String sql = "SELECT location_text, inventory_text, created_at FROM freeze_snapshots WHERE target_uuid = ? ORDER BY created_at DESC LIMIT 1";
                try (var statement = connection.prepareStatement(sql)) {
                    statement.setString(1, targetUuid);
                    try (var results = statement.executeQuery()) {
                        if (results.next()) {
                            snapshot = new SnapshotRow(results.getString("location_text"), results.getString("inventory_text"), results.getLong("created_at"));
                        }
                    }
                } catch (SQLException e) {
                    plugin.getLogger().log(Level.WARNING, "No se pudo consultar el snapshot de freeze.", e);
                }
            }
            SnapshotRow finalSnapshot = snapshot;
            onMainThread(() -> callback.accept(finalSnapshot));
        });
    }

    /** A freeze-time snapshot: where the target was, what they had, and when it was taken. */
    public record SnapshotRow(String locationText, String inventoryText, long createdAt) {
    }

    /** Sanction counts by type for one player - the target's own history, not a staff member's activity. */
    public void querySanctionCounts(String targetUuid, Consumer<Map<String, Integer>> callback) {
        worker.execute(() -> {
            Map<String, Integer> counts = new LinkedHashMap<>();
            if (connection != null) {
                String sql = "SELECT action_type, COUNT(*) AS cnt FROM staff_actions WHERE target_uuid = ? AND action_type LIKE 'SANCTION_%' GROUP BY action_type";
                try (var statement = connection.prepareStatement(sql)) {
                    statement.setString(1, targetUuid);
                    try (var results = statement.executeQuery()) {
                        while (results.next()) {
                            counts.put(results.getString("action_type"), results.getInt("cnt"));
                        }
                    }
                } catch (SQLException e) {
                    plugin.getLogger().log(Level.WARNING, "No se pudieron consultar sanciones del jugador.", e);
                }
            }
            onMainThread(() -> callback.accept(counts));
        });
    }

    /** Saves a player report and hands back its new row ID, so it can be referenced later (e.g. to resolve it). */
    public void logReport(String reporterUuid, String reporterName, String targetUuid, String targetName, String reason, Consumer<Integer> onSaved) {
        worker.execute(() -> {
            int generatedId = -1;
            if (connection != null) {
                try {
                    generatedId = ReportRepository.submit(connection, reporterUuid, reporterName, targetUuid,
                            targetName, reason, System.currentTimeMillis());
                } catch (SQLException e) {
                    plugin.getLogger().log(Level.WARNING, "No se pudo guardar el reporte.", e);
                }
            }
            int finalId = generatedId;
            if (onSaved != null) {
                onMainThread(() -> onSaved.accept(finalId));
            }
        });
    }

    /** Most recent unresolved reports, newest first. */
    public void queryPendingReports(int limit, Consumer<List<ReportRow>> callback) {
        worker.execute(() -> {
            List<ReportRow> reports = new java.util.ArrayList<>();
            if (connection != null) {
                String sql = "SELECT id, reporter_name, target_name, reason, created_at FROM player_reports WHERE resolved = 0 ORDER BY created_at DESC LIMIT ?";
                try (var statement = connection.prepareStatement(sql)) {
                    statement.setInt(1, limit);
                    try (var results = statement.executeQuery()) {
                        while (results.next()) {
                            reports.add(new ReportRow(results.getInt("id"), results.getString("reporter_name"),
                                    results.getString("target_name"), results.getString("reason"), results.getLong("created_at")));
                        }
                    }
                } catch (SQLException e) {
                    plugin.getLogger().log(Level.WARNING, "No se pudieron consultar los reportes.", e);
                }
            }
            onMainThread(() -> callback.accept(reports));
        });
    }

    public void resolveReport(int reportId, String resolvedByName, Consumer<Boolean> callback) {
        decideReport(reportId, resolvedByName, ReportRepository.State.RESOLVED,
                result -> { if (callback != null) callback.accept(Boolean.TRUE.equals(result)); });
    }

    public void decideReport(int id, String name, ReportRepository.State state, Consumer<Boolean> callback) {
        worker.execute(() -> {
            try {
                String owner = ReportRepository.owner(connection,id);
                boolean changed = ReportRepository.decide(connection, id, name, state);
                onMainThread(() -> {
                    callback.accept(changed);
                    if (changed) com.freddyold.fstaffcore.reports.ReportStatus.notifyOwner(
                            plugin,owner,id,state == ReportRepository.State.RESOLVED);
                });
            } catch (SQLException error) {
                plugin.getLogger().log(Level.WARNING, "No se pudo cerrar el reporte.", error);
                onMainThread(() -> callback.accept(null));
            }
        });
    }

    public void ownReports(String author, int id, Consumer<List<ReportRepository.Receipt>> callback) {
        worker.execute(() -> {
            try {
                var rows = ReportRepository.receipts(connection, author, id);
                onMainThread(() -> callback.accept(rows));
            } catch (SQLException error) {
                plugin.getLogger().log(Level.WARNING,"Error consultando comprobantes",error);
                onMainThread(() -> callback.accept(null));
            }
        });
    }

    public void reportSummary(Consumer<ReportRepository.Summary> callback) {
        worker.execute(() -> {
            try {
                var summary = ReportRepository.summary(connection);
                onMainThread(() -> callback.accept(summary));
            } catch (SQLException error) {
                plugin.getLogger().log(Level.WARNING,"Error consultando resumen",error);
                onMainThread(() -> callback.accept(null));
            }
        });
    }

    public void reportPage(ReportRepository.State state, boolean oldest, String filter,
                           int number, Consumer<ReportRepository.Page> callback) {
        worker.execute(() -> {
            try {
                var page = ReportRepository.page(connection, state, oldest, filter, number);
                onMainThread(() -> callback.accept(page));
            } catch (SQLException error) {
                plugin.getLogger().log(Level.WARNING, "No se pudo cargar la bandeja.", error);
                onMainThread(() -> callback.accept(null));
            }
        });
    }

    /** One pending report: who reported whom, why, and when. */
    public record ReportRow(int id, String reporterName, String targetName, String reason, long createdAt) {
    }

    /**
     * Raw, unaggregated staff_actions rows - unlike queryStaffSummary
     * (which only counts by type), this is for actually reviewing what a
     * staff member did action-by-action, to check for abuse of power.
     */
    public void queryRecentActions(String staffUuidOrNull, int limit, Consumer<List<ActionRow>> callback) {
        worker.execute(() -> {
            List<ActionRow> actions = new java.util.ArrayList<>();
            if (connection != null) {
                String sql = staffUuidOrNull == null
                        ? "SELECT staff_uuid, target_uuid, action_type, detail, created_at FROM staff_actions ORDER BY created_at DESC LIMIT ?"
                        : "SELECT staff_uuid, target_uuid, action_type, detail, created_at FROM staff_actions WHERE staff_uuid = ? ORDER BY created_at DESC LIMIT ?";
                try (var statement = connection.prepareStatement(sql)) {
                    if (staffUuidOrNull == null) {
                        statement.setInt(1, limit);
                    } else {
                        statement.setString(1, staffUuidOrNull);
                        statement.setInt(2, limit);
                    }
                    try (var results = statement.executeQuery()) {
                        while (results.next()) {
                            actions.add(new ActionRow(results.getString("staff_uuid"), results.getString("target_uuid"),
                                    results.getString("action_type"), results.getString("detail"), results.getLong("created_at")));
                        }
                    }
                } catch (SQLException e) {
                    plugin.getLogger().log(Level.WARNING, "No se pudo consultar el log de auditoría.", e);
                }
            }
            onMainThread(() -> callback.accept(actions));
        });
    }

    /** One raw entry from the audit log. */
    public record ActionRow(String staffUuid, String targetUuid, String actionType, String detail, long createdAt) {
    }

    /** Saves a ban with full context - who, why, and for how long - separate from the generic staff_actions log. */
    public void logBan(String targetUuid, String targetName, String staffUuid, String staffName, String reason, String durationLabelOrNull) {
        worker.execute(() -> {
            if (connection == null) {
                return;
            }
            String sql = "INSERT INTO player_bans (target_uuid, target_name, staff_uuid, staff_name, reason, duration_label, banned_at) VALUES (?, ?, ?, ?, ?, ?, ?)";
            try (var statement = connection.prepareStatement(sql)) {
                statement.setString(1, targetUuid);
                statement.setString(2, targetName);
                statement.setString(3, staffUuid);
                statement.setString(4, staffName);
                statement.setString(5, reason);
                statement.setString(6, durationLabelOrNull);
                statement.setLong(7, System.currentTimeMillis());
                statement.executeUpdate();
            } catch (SQLException e) {
                plugin.getLogger().log(Level.WARNING, "No se pudo guardar el ban.", e);
            }
        });
    }

    /** Marks the target's most recent active ban as lifted, with who did it and why. */
    public void markBanLifted(String targetUuid, String unbannedByName, String unbanReason) {
        markBanLifted(targetUuid, null, unbannedByName, unbanReason);
    }

    public void markBanLifted(String targetUuid, String banKey, String unbannedByName, String unbanReason) {
        worker.execute(() -> {
            if (connection == null) {
                return;
            }
            String sql = """
                    UPDATE player_bans SET active = 0, unbanned_by = ?, unban_reason = ?, unbanned_at = ?
                    WHERE id = (SELECT id FROM player_bans WHERE target_uuid = ? AND active = 1 AND ban_kind = 'NAME'
                    AND (? IS NULL OR ban_key = ?) ORDER BY id DESC LIMIT 1)
                    """;
            try (var statement = connection.prepareStatement(sql)) {
                statement.setString(1, unbannedByName);
                statement.setString(2, unbanReason);
                statement.setLong(3, System.currentTimeMillis());
                statement.setString(4, targetUuid);
                statement.setString(5, banKey == null ? null : banKey.toLowerCase(java.util.Locale.ROOT));
                statement.setString(6, banKey == null ? null : banKey.toLowerCase(java.util.Locale.ROOT));
                statement.executeUpdate();
            } catch (SQLException e) {
                plugin.getLogger().log(Level.WARNING, "No se pudo actualizar el registro de desbaneo.", e);
            }
        });
    }

    /**
     * Marks a temp ban as run-its-course, not staff-lifted - unbanned_by
     * stays null so the history GUI can tell "expired naturally" (shown
     * as glowstone dust) apart from "a staff member manually revoked it"
     * (shown as redstone with their reason).
     */
    public void markBanExpiredNaturally(String targetUuid, String durationLabel, long bannedAt) {
        worker.execute(() -> {
            if (connection == null) {
                return;
            }
            String sql = """
                    UPDATE player_bans SET active = 0, unbanned_at = ?
                    WHERE target_uuid = ? AND duration_label = ? AND banned_at = ? AND active = 1
                    """;
            try (var statement = connection.prepareStatement(sql)) {
                statement.setLong(1, System.currentTimeMillis());
                statement.setString(2, targetUuid);
                statement.setString(3, durationLabel);
                statement.setLong(4, bannedAt);
                statement.executeUpdate();
            } catch (SQLException e) {
                plugin.getLogger().log(Level.WARNING, "No se pudo marcar el ban como expirado.", e);
            }
        });
    }

    /** Every ban still marked active whose duration has actually run out - used to sweep natural expirations. */
    public void queryExpiredActiveBans(Consumer<List<String>> callback) {
        worker.execute(() -> {
            List<String> targetUuids = new java.util.ArrayList<>();
            if (connection != null) {
                String sql = "SELECT target_uuid, duration_label, banned_at FROM player_bans WHERE active = 1 AND duration_label IS NOT NULL";
                try (var statement = connection.prepareStatement(sql); var results = statement.executeQuery()) {
                    while (results.next()) {
                        targetUuids.add(results.getString("target_uuid") + "|" + results.getString("duration_label") + "|" + results.getLong("banned_at"));
                    }
                } catch (SQLException e) {
                    plugin.getLogger().log(Level.WARNING, "No se pudo revisar bans temporales activos.", e);
                }
            }
            onMainThread(() -> callback.accept(targetUuids));
        });
    }

    /** Full ban history for one player, newest first. */
    public void queryBanHistory(String targetUuid, Consumer<List<BanRow>> callback) {
        worker.execute(() -> {
            List<BanRow> bans = new java.util.ArrayList<>();
            if (connection != null) {
                String sql = "SELECT staff_name, reason, duration_label, banned_at, active, unbanned_by, unban_reason, unbanned_at "
                        + "FROM player_bans WHERE target_uuid = ? ORDER BY banned_at DESC";
                try (var statement = connection.prepareStatement(sql)) {
                    statement.setString(1, targetUuid);
                    try (var results = statement.executeQuery()) {
                        while (results.next()) {
                            bans.add(new BanRow(
                                    results.getString("staff_name"), results.getString("reason"),
                                    results.getString("duration_label"), results.getLong("banned_at"),
                                    results.getInt("active") == 1, results.getString("unbanned_by"),
                                    results.getString("unban_reason"), results.getLong("unbanned_at")));
                        }
                    }
                } catch (SQLException e) {
                    plugin.getLogger().log(Level.WARNING, "No se pudo consultar el historial de bans.", e);
                }
            }
            onMainThread(() -> callback.accept(bans));
        });
    }

    /** One ban record: who applied it, why, for how long, and - if lifted - who lifted it and why. */
    public record BanRow(String staffName, String reason, String durationLabel, long bannedAt,
                          boolean active, String unbannedBy, String unbanReason, long unbannedAt) {
    }

    /** Same shape as logBan/markBanLifted/queryBanHistory, for mutes. */
    public void logMute(String targetUuid, String targetName, String staffUuid, String staffName, String reason, String durationLabelOrNull) {
        worker.execute(() -> {
            if (connection == null) {
                return;
            }
            String sql = "INSERT INTO player_mutes (target_uuid, target_name, staff_uuid, staff_name, reason, duration_label, muted_at) VALUES (?, ?, ?, ?, ?, ?, ?)";
            try (var statement = connection.prepareStatement(sql)) {
                statement.setString(1, targetUuid);
                statement.setString(2, targetName);
                statement.setString(3, staffUuid);
                statement.setString(4, staffName);
                statement.setString(5, reason);
                statement.setString(6, durationLabelOrNull);
                statement.setLong(7, System.currentTimeMillis());
                statement.executeUpdate();
            } catch (SQLException e) {
                plugin.getLogger().log(Level.WARNING, "No se pudo guardar el mute.", e);
            }
        });
    }

    public void markMuteLifted(String targetUuid, String unmutedByName, String unmuteReason) {
        worker.execute(() -> {
            if (connection == null) {
                return;
            }
            String sql = """
                    UPDATE player_mutes SET active = 0, unmuted_by = ?, unmute_reason = ?, unmuted_at = ?
                    WHERE id = (SELECT id FROM player_mutes WHERE target_uuid = ? AND active = 1 ORDER BY muted_at DESC LIMIT 1)
                    """;
            try (var statement = connection.prepareStatement(sql)) {
                statement.setString(1, unmutedByName);
                statement.setString(2, unmuteReason);
                statement.setLong(3, System.currentTimeMillis());
                statement.setString(4, targetUuid);
                statement.executeUpdate();
            } catch (SQLException e) {
                plugin.getLogger().log(Level.WARNING, "No se pudo actualizar el registro de desmuteo.", e);
            }
        });
    }

    /** Mirrors markBanExpiredNaturally, for mutes. */
    public void markMuteExpiredNaturally(String targetUuid, String durationLabel, long mutedAt) {
        worker.execute(() -> {
            if (connection == null) {
                return;
            }
            String sql = """
                    UPDATE player_mutes SET active = 0, unmuted_at = ?
                    WHERE target_uuid = ? AND duration_label = ? AND muted_at = ? AND active = 1
                    """;
            try (var statement = connection.prepareStatement(sql)) {
                statement.setLong(1, System.currentTimeMillis());
                statement.setString(2, targetUuid);
                statement.setString(3, durationLabel);
                statement.setLong(4, mutedAt);
                statement.executeUpdate();
            } catch (SQLException e) {
                plugin.getLogger().log(Level.WARNING, "No se pudo marcar el mute como expirado.", e);
            }
        });
    }

    /** Mirrors queryExpiredActiveBans, for mutes. */
    public void queryExpiredActiveMutes(Consumer<List<String>> callback) {
        worker.execute(() -> {
            List<String> targetUuids = new java.util.ArrayList<>();
            if (connection != null) {
                String sql = "SELECT target_uuid, duration_label, muted_at FROM player_mutes WHERE active = 1 AND duration_label IS NOT NULL";
                try (var statement = connection.prepareStatement(sql); var results = statement.executeQuery()) {
                    while (results.next()) {
                        targetUuids.add(results.getString("target_uuid") + "|" + results.getString("duration_label") + "|" + results.getLong("muted_at"));
                    }
                } catch (SQLException e) {
                    plugin.getLogger().log(Level.WARNING, "No se pudo revisar mutes temporales activos.", e);
                }
            }
            onMainThread(() -> callback.accept(targetUuids));
        });
    }

    public void queryMuteHistory(String targetUuid, Consumer<List<MuteRow>> callback) {
        worker.execute(() -> {
            List<MuteRow> mutes = new java.util.ArrayList<>();
            if (connection != null) {
                String sql = "SELECT staff_name, reason, duration_label, muted_at, active, unmuted_by, unmute_reason, unmuted_at "
                        + "FROM player_mutes WHERE target_uuid = ? ORDER BY muted_at DESC";
                try (var statement = connection.prepareStatement(sql)) {
                    statement.setString(1, targetUuid);
                    try (var results = statement.executeQuery()) {
                        while (results.next()) {
                            mutes.add(new MuteRow(
                                    results.getString("staff_name"), results.getString("reason"),
                                    results.getString("duration_label"), results.getLong("muted_at"),
                                    results.getInt("active") == 1, results.getString("unmuted_by"),
                                    results.getString("unmute_reason"), results.getLong("unmuted_at")));
                        }
                    }
                } catch (SQLException e) {
                    plugin.getLogger().log(Level.WARNING, "No se pudo consultar el historial de mutes.", e);
                }
            }
            onMainThread(() -> callback.accept(mutes));
        });
    }

    /** One mute record - same shape as BanRow. */
    public record MuteRow(String staffName, String reason, String durationLabel, long mutedAt,
                           boolean active, String unmutedBy, String unmuteReason, long unmutedAt) {
    }

    /** Mutes activos para restaurar la proteccion despues de reiniciar. */
    public void queryActiveMutes(Consumer<List<ActiveMuteRow>> callback) {
        worker.execute(() -> {
            List<ActiveMuteRow> mutes = new java.util.ArrayList<>();
            if (connection != null) {
                String sql = "SELECT target_uuid, duration_label, muted_at, runtime_created, expires_at FROM player_mutes WHERE active = 1 ORDER BY muted_at ASC";
                try (var statement = connection.prepareStatement(sql); var results = statement.executeQuery()) {
                    while (results.next()) {
                        mutes.add(new ActiveMuteRow(results.getString("target_uuid"),
                                results.getString("duration_label"), results.getLong("muted_at"),
                                results.getLong("runtime_created"), results.getLong("expires_at")));
                    }
                } catch (SQLException e) {
                    plugin.getLogger().log(Level.WARNING, "No se pudieron restaurar los mutes activos.", e);
                }
            }
            onMainThread(() -> callback.accept(mutes));
        });
    }

    public record ActiveMuteRow(String targetUuid, String durationLabel, long mutedAt, long runtimeCreated, long expiresAt) {
    }

    /** Kicks have no "lifted" state (they're instantaneous) - just the plain log filtered to kicks. */
    public void queryKickHistory(String targetUuid, Consumer<List<KickRow>> callback) {
        worker.execute(() -> {
            List<KickRow> kicks = new java.util.ArrayList<>();
            if (connection != null) {
                String sql = "SELECT staff_uuid, detail, created_at FROM staff_actions WHERE target_uuid = ? AND action_type = 'SANCTION_KICK' ORDER BY created_at DESC";
                try (var statement = connection.prepareStatement(sql)) {
                    statement.setString(1, targetUuid);
                    try (var results = statement.executeQuery()) {
                        while (results.next()) {
                            kicks.add(new KickRow(results.getString("staff_uuid"), results.getString("detail"),
                                    results.getLong("created_at")));
                        }
                    }
                } catch (SQLException e) {
                    plugin.getLogger().log(Level.WARNING, "No se pudo consultar el historial de kicks.", e);
                }
            }
            onMainThread(() -> callback.accept(kicks.stream()
                    .map(kick -> new KickRow(resolveOfflineName(kick.staffName()), kick.reason(), kick.createdAt()))
                    .toList()));
        });
    }

    /** One kick: who did it, why, and when - kicks can't be "reversed" so there's no active/lifted concept. */
    public record KickRow(String staffName, String reason, long createdAt) {
    }

    private String resolveOfflineName(String uuidString) {
        try {
            String name = Bukkit.getOfflinePlayer(java.util.UUID.fromString(uuidString)).getName();
            return name != null ? name : uuidString;
        } catch (IllegalArgumentException e) {
            return uuidString;
        }
    }

    /**
     * Records this player connecting from this IP (first_seen kept, last_seen
     * bumped every time). Used only for alt-account detection - see
     * queryOtherPlayersOnIp - never displayed as "current live location".
     */
    public void recordPlayerIp(String playerUuid, String playerName, String ip) {
        worker.execute(() -> {
            if (connection == null) {
                return;
            }
            String sql = """
                    INSERT INTO player_ips (player_uuid, player_name, ip, first_seen, last_seen) VALUES (?, ?, ?, ?, ?)
                    ON CONFLICT(player_uuid, ip) DO UPDATE SET last_seen = excluded.last_seen, player_name = excluded.player_name
                    """;
            try (var statement = connection.prepareStatement(sql)) {
                long now = System.currentTimeMillis();
                statement.setString(1, playerUuid);
                statement.setString(2, playerName);
                statement.setString(3, ip);
                statement.setLong(4, now);
                statement.setLong(5, now);
                statement.executeUpdate();
            } catch (SQLException e) {
                plugin.getLogger().log(Level.WARNING, "No se pudo registrar la IP del jugador.", e);
            }
        });
    }

    /** Every OTHER player who has ever connected from this IP - the core of alt-account detection. */
    public void queryOtherPlayersOnIp(String ip, String excludingUuid, Consumer<List<String>> callback) {
        worker.execute(() -> {
            List<String> names = new java.util.ArrayList<>();
            if (connection != null) {
                String sql = "SELECT DISTINCT player_name FROM player_ips WHERE ip = ? AND player_uuid != ?";
                try (var statement = connection.prepareStatement(sql)) {
                    statement.setString(1, ip);
                    statement.setString(2, excludingUuid);
                    try (var results = statement.executeQuery()) {
                        while (results.next()) {
                            names.add(results.getString("player_name"));
                        }
                    }
                } catch (SQLException e) {
                    plugin.getLogger().log(Level.WARNING, "No se pudo consultar jugadores con la misma IP.", e);
                }
            }
            onMainThread(() -> callback.accept(names));
        });
    }

    /**
     * Checks whether this account OR this IP has already triggered the given
     * one-time easter egg. Checking both is what makes it genuinely "one per
     * person" instead of just "one per account" - an alt account on the same
     * connection doesn't get a second reward.
     */
    public void hasTriggeredEasterEgg(String easterEggId, String playerUuid, String playerIp, Consumer<Boolean> callback) {
        worker.execute(() -> {
            boolean found = false;
            if (connection != null) {
                String sql = "SELECT 1 FROM easter_egg_triggers WHERE easter_egg_id = ? AND (player_uuid = ? OR player_ip = ?) LIMIT 1";
                try (var statement = connection.prepareStatement(sql)) {
                    statement.setString(1, easterEggId);
                    statement.setString(2, playerUuid);
                    statement.setString(3, playerIp);
                    try (var results = statement.executeQuery()) {
                        found = results.next();
                    }
                } catch (SQLException e) {
                    plugin.getLogger().log(Level.WARNING, "No se pudo consultar el easter egg " + easterEggId + ".", e);
                }
            }
            boolean finalFound = found;
            onMainThread(() -> callback.accept(finalFound));
        });
    }

    public void recordEasterEggTrigger(String easterEggId, String playerUuid, String playerIp) {
        worker.execute(() -> {
            if (connection == null) {
                return;
            }
            String sql = "INSERT INTO easter_egg_triggers (easter_egg_id, player_uuid, player_ip, triggered_at) VALUES (?, ?, ?, ?)";
            try (var statement = connection.prepareStatement(sql)) {
                statement.setString(1, easterEggId);
                statement.setString(2, playerUuid);
                statement.setString(3, playerIp);
                statement.setLong(4, System.currentTimeMillis());
                statement.executeUpdate();
            } catch (SQLException e) {
                plugin.getLogger().log(Level.WARNING, "No se pudo guardar el disparo del easter egg " + easterEggId + ".", e);
            }
        });
    }

    /** Reclama el easter egg en una sola operacion para evitar dobles premios. */
    public void claimEasterEgg(String easterEggId, String playerUuid, String playerIp, Consumer<Boolean> callback) {
        claimEasterEgg(easterEggId, playerUuid, playerIp, false, claim -> callback.accept(claim != null));
    }

    /** Reserva la sorpresa hasta que el hilo del servidor confirme la entrega. */
    public void claimEasterEggReservation(String easterEggId, String playerUuid, String playerIp, Consumer<EasterEggClaim> callback) {
        claimEasterEgg(easterEggId, playerUuid, playerIp, true, callback);
    }

    private void claimEasterEgg(String easterEggId, String playerUuid, String playerIp, boolean reserve, Consumer<EasterEggClaim> callback) {
        worker.execute(() -> {
            EasterEggClaim claim = null;
            if (connection != null) {
                try {
                    claim = EasterEggRepository.claim(connection, easterEggId, playerUuid, playerIp);
                    if (reserve && claim != null) pendingEasterEggClaims.put(claim.rowId(), claim);
                } catch (SQLException error) {
                    plugin.getLogger().log(Level.WARNING, "No se pudo reclamar el easter egg " + easterEggId + ".", error);
                }
            }
            EasterEggClaim finalClaim = claim;
            onMainThread(() -> callback.accept(finalClaim));
        });
    }

    /** Solo libera reservas propias; una fila anterior o de otra persona nunca se toca. */
    public void completeEasterEggClaim(EasterEggClaim claim, boolean delivered) {
        if (claim == null) return;
        worker.execute(() -> {
            if (!claim.equals(pendingEasterEggClaims.get(claim.rowId()))) return;
            try {
                if (!delivered && connection != null) EasterEggRepository.release(connection, claim);
                pendingEasterEggClaims.remove(claim.rowId(), claim);
            } catch (SQLException error) {
                plugin.getLogger().log(Level.WARNING, "No se pudo liberar una sorpresa pendiente.", error);
            }
        });
    }

    /** How many different people have ever triggered this easter egg - used by /fs credits. */
    public void countEasterEggTriggers(String easterEggId, Consumer<Integer> callback) {
        worker.execute(() -> {
            int count = 0;
            if (connection != null) {
                String sql = "SELECT COUNT(*) AS cnt FROM easter_egg_triggers WHERE easter_egg_id = ?";
                try (var statement = connection.prepareStatement(sql)) {
                    statement.setString(1, easterEggId);
                    try (var results = statement.executeQuery()) {
                        if (results.next()) {
                            count = results.getInt("cnt");
                        }
                    }
                } catch (SQLException e) {
                    plugin.getLogger().log(Level.WARNING, "No se pudo contar disparos del easter egg " + easterEggId + ".", e);
                }
            }
            int finalCount = count;
            onMainThread(() -> callback.accept(finalCount));
        });
    }

    public void close() {
        worker.close(() -> {
            if (connection != null) {
                for (EasterEggClaim claim : pendingEasterEggClaims.values()) {
                    try { EasterEggRepository.release(connection, claim); }
                    catch (SQLException error) { plugin.getLogger().log(Level.WARNING, "No se pudo liberar una sorpresa al cerrar.", error); }
                }
                pendingEasterEggClaims.clear();
                try {
                    connection.close();
                } catch (SQLException e) {
                    plugin.getLogger().log(Level.WARNING, "Error cerrando la base de datos.", e);
                }
            }
        });
    }

    private void onMainThread(Runnable callback) {
        if (plugin.isShuttingDown() || !plugin.isEnabled()) {
            return;
        }
        try {
            plugin.getServer().getScheduler().runTask(plugin, () -> {
                if (!plugin.isShuttingDown()) {
                    callback.run();
                }
            });
        } catch (org.bukkit.plugin.IllegalPluginAccessException ignored) {
            // El servidor pudo apagar el plugin justo antes de programar la respuesta.
        }
    }
}
