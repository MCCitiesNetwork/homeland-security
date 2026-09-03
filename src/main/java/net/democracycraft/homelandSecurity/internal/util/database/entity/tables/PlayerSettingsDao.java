package net.democracycraft.homelandSecurity.internal.util.database.entity.tables;

import net.democracycraft.democracyLib.api.database.annotations.Column;
import net.democracycraft.democracyLib.api.database.annotations.PrimaryKey;
import net.democracycraft.democracyLib.api.database.annotations.SqlType;
import net.democracycraft.democracyLib.api.database.annotations.Table;

import java.util.UUID;

/**
 * One row per player holding their personal plugin preferences. Grown by columns, not by tables:
 * the next per-player toggle belongs here, next to performance mode.
 */
@Table("player_settings")
public interface PlayerSettingsDao {

    @Column(name = "player_unique_identifier", nullable = false, type = SqlType.VARCHAR, length = 36)
    @PrimaryKey
    UUID getPlayerUniqueIdentifier();

    @Column(name = "performance_mode", nullable = false, type = SqlType.BOOLEAN)
    boolean isPerformanceMode();

    /**
     * Whether the player has consented to being killed: their death opens no case, and so leaves
     * nobody to be charged for it.
     */
    @Column(name = "consent_to_kills", nullable = false, type = SqlType.BOOLEAN)
    boolean isConsentToKills();

}
