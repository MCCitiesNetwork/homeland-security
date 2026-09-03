package net.democracycraft.homelandSecurity.internal.util.database.entity.tables;

import net.democracycraft.democracyLib.api.database.annotations.Column;
import net.democracycraft.democracyLib.api.database.annotations.PrimaryKey;
import net.democracycraft.democracyLib.api.database.annotations.SqlType;
import net.democracycraft.democracyLib.api.database.annotations.Table;

import java.util.UUID;

/**
 * How many times one player has killed one specific victim, with the decay checkpoint the count
 * is advanced from - the sentence model: the row plus elapsed time is the exact current count at
 * any instant. One kill falls off the count every configured period; a row that reaches zero is
 * deleted.
 */
@Table("player_kill_pairs")
public interface PlayerKillPairDao {

    @Column(name = "pair_uuid", nullable = false, type = SqlType.VARCHAR, length = 36)
    @PrimaryKey
    UUID getPairUuid();

    @Column(name = "killer_unique_identifier", nullable = false, type = SqlType.VARCHAR, length = 36)
    UUID getKillerUniqueIdentifier();

    @Column(name = "victim_unique_identifier", nullable = false, type = SqlType.VARCHAR, length = 36)
    UUID getVictimUniqueIdentifier();

    @Column(name = "kill_count", nullable = false, type = SqlType.INT)
    int getKillCount();

    @Column(name = "last_decay_at_epoch_ms", nullable = false, type = SqlType.BIGINT)
    long getLastDecayAtEpochMs();

}
