package net.democracycraft.homelandSecurity.internal.util.database.repo.load.repo;

import net.democracycraft.homelandSecurity.internal.util.database.MySQLManager;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.Objects;
import java.util.UUID;

/**
 * Helper for "snapshot replace" patterns.
 * <p>
 * Many persistence writes are logically "replace all rows for investigation_uuid".
 * This helper centralizes that DELETE statement so the rest of the codebase does
 * not scatter ad-hoc SQL.
 */
public final class SnapshotReplaceRepository {

    private final MySQLManager mysql;

    public SnapshotReplaceRepository(MySQLManager mysql) {
        this.mysql = Objects.requireNonNull(mysql, "mysql");
    }

    public void deleteByInvestigationUuid(Connection conn, String table, UUID investigationUuid) {
        Objects.requireNonNull(conn, "conn");
        Objects.requireNonNull(table, "table");
        Objects.requireNonNull(investigationUuid, "investigationUuid");

        String sql = "DELETE FROM `" + table + "` WHERE investigation_uuid=?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, investigationUuid.toString());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Failed snapshot delete table=" + table + " investigation=" + investigationUuid, e);
        }
    }

    public void deleteDamages(Connection conn, UUID investigationUuid) {
        deleteByInvestigationUuid(conn, "damages", investigationUuid);
    }

    public void deleteItemClues(Connection conn, UUID investigationUuid) {
        deleteByInvestigationUuid(conn, "item_clues", investigationUuid);
    }

    public void deletePlayerCorpseClues(Connection conn, UUID investigationUuid) {
        deleteByInvestigationUuid(conn, "player_corpse_clues", investigationUuid);
    }

    public void deleteTameableCorpseClues(Connection conn, UUID investigationUuid) {
        deleteByInvestigationUuid(conn, "tameable_corpse_clues", investigationUuid);
    }
}

