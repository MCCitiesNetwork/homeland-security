package net.democracycraft.homelandSecurity.internal.util.database.entity.tables;

import net.democracycraft.democracyLib.api.database.annotations.Column;
import net.democracycraft.democracyLib.api.database.annotations.PrimaryKey;
import net.democracycraft.democracyLib.api.database.annotations.SqlType;
import net.democracycraft.democracyLib.api.database.annotations.Table;

import java.util.UUID;

/**
 * How many kills one player carries across all victims, with its own decay checkpoint -
 * fundamentally separate from the per-victim pairs: its own count, its own clock, its own
 * configured period. One kill falls off every period; a row at zero is deleted.
 */
@Table("player_kill_totals")
public interface PlayerKillTotalDao {

    @Column(name = "killer_unique_identifier", nullable = false, type = SqlType.VARCHAR, length = 36)
    @PrimaryKey
    UUID getKillerUniqueIdentifier();

    @Column(name = "kill_count", nullable = false, type = SqlType.INT)
    int getKillCount();

    @Column(name = "last_decay_at_epoch_ms", nullable = false, type = SqlType.BIGINT)
    long getLastDecayAtEpochMs();

}
