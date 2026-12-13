package com.freddyold.fstaffcore.storage;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;

/** Una reserva lleva la identidad exacta de la fila que acabamos de crear. */
final class EasterEggRepository {
    private EasterEggRepository() { }

    static StorageManager.EasterEggClaim claim(Connection connection, String eggId, String uuid, String ip) throws SQLException {
        synchronized (connection) {
            connection.setAutoCommit(false);
            try {
                String checkSql = "SELECT 1 FROM easter_egg_triggers WHERE easter_egg_id = ? AND (player_uuid = ? OR player_ip = ?) LIMIT 1";
                try (var check = connection.prepareStatement(checkSql)) {
                    check.setString(1, eggId); check.setString(2, uuid); check.setString(3, ip);
                    try (var rows = check.executeQuery()) { if (rows.next()) { connection.rollback(); return null; } }
                }
                String insertSql = "INSERT INTO easter_egg_triggers (easter_egg_id, player_uuid, player_ip, triggered_at) VALUES (?, ?, ?, ?)";
                try (var insert = connection.prepareStatement(insertSql, Statement.RETURN_GENERATED_KEYS)) {
                    insert.setString(1, eggId); insert.setString(2, uuid); insert.setString(3, ip);
                    insert.setLong(4, System.currentTimeMillis());
                    if (insert.executeUpdate() != 1) throw new SQLException("La reserva no creo una fila.");
                    try (var keys = insert.getGeneratedKeys()) {
                        if (!keys.next()) throw new SQLException("Falta la identidad de la reserva.");
                        var claim = new StorageManager.EasterEggClaim(keys.getLong(1), eggId, uuid, ip);
                        connection.commit();
                        return claim;
                    }
                }
            } catch (SQLException error) {
                connection.rollback();
                throw error;
            } finally {
                connection.setAutoCommit(true);
            }
        }
    }

    static boolean release(Connection connection, StorageManager.EasterEggClaim claim) throws SQLException {
        String sql = "DELETE FROM easter_egg_triggers WHERE id = ? AND easter_egg_id = ? AND player_uuid = ? AND player_ip IS ?";
        try (var delete = connection.prepareStatement(sql)) {
            delete.setLong(1, claim.rowId()); delete.setString(2, claim.easterEggId());
            delete.setString(3, claim.playerUuid()); delete.setString(4, claim.playerIp());
            return delete.executeUpdate() == 1;
        }
    }
}
