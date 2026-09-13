package net.democracycraft.homelandSecurity.internal.util.database.entity.tables;

import net.democracycraft.democracyLib.api.database.annotations.Column;
import net.democracycraft.democracyLib.api.database.annotations.PrimaryKey;
import net.democracycraft.democracyLib.api.database.annotations.SqlType;
import net.democracycraft.democracyLib.api.database.annotations.Table;

import java.util.UUID;

/**
 * One viewer inside a replay: everything needed to put them back where the command found them.
 * <p>
 * Replays are not persisted - this row is not the replay, it is the restore guarantee. It is
 * written before the viewer is moved and deleted only after they are restored, so a disconnection
 * or a server shutdown mid-replay always leaves a row behind for the join-side restore to find.
 */
@Table("replay_sessions")
public interface ReplaySessionDao {

    @Column(name = "viewer_unique_identifier", nullable = false, type = SqlType.VARCHAR, length = 36)
    @PrimaryKey
    UUID getViewerUniqueIdentifier();

    @Column(name = "investigation_unique_identifier", nullable = false, type = SqlType.VARCHAR, length = 36)
    UUID getInvestigationUniqueIdentifier();

    @Column(name = "world_unique_identifier", nullable = false, type = SqlType.VARCHAR, length = 36)
    UUID getWorldUniqueIdentifier();

    @Column(name = "x", nullable = false, type = SqlType.DOUBLE)
    double getX();

    @Column(name = "y", nullable = false, type = SqlType.DOUBLE)
    double getY();

    @Column(name = "z", nullable = false, type = SqlType.DOUBLE)
    double getZ();

    @Column(name = "yaw", nullable = false, type = SqlType.DOUBLE)
    double getYaw();

    @Column(name = "pitch", nullable = false, type = SqlType.DOUBLE)
    double getPitch();

    @Column(name = "original_gamemode", nullable = false, type = SqlType.VARCHAR, length = 16)
    String getOriginalGamemode();

    @Column(name = "started_at_epoch_ms", nullable = false, type = SqlType.BIGINT)
    long getStartedAtEpochMs();
}
