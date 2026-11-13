package net.democracycraft.homelandSecurity.internal.util.database.mapper;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.UUID;

/**
 * Reads and writes {@code player_kill_pairs}.
 */
public interface PlayerKillPairMapper {

    @Select("""
            SELECT pair_uuid, killer_unique_identifier, victim_unique_identifier, kill_count,
                   last_decay_at_epoch_ms
            FROM player_kill_pairs
            """)
    @NotNull List<PlayerKillPairRow> selectAll();

    /** Writes the whole row. A row already stored under its key has every column replaced. */
    @Insert("""
            INSERT INTO player_kill_pairs (pair_uuid, killer_unique_identifier, victim_unique_identifier,
                                           kill_count, last_decay_at_epoch_ms)
            VALUES (#{pairUuid}, #{killerUniqueIdentifier}, #{victimUniqueIdentifier}, #{killCount},
                    #{lastDecayAtEpochMs})
            ON DUPLICATE KEY UPDATE
                killer_unique_identifier = VALUES(killer_unique_identifier),
                victim_unique_identifier = VALUES(victim_unique_identifier),
                kill_count = VALUES(kill_count),
                last_decay_at_epoch_ms = VALUES(last_decay_at_epoch_ms)
            """)
    void upsert(@NotNull PlayerKillPairRow row);

    @Delete("DELETE FROM player_kill_pairs WHERE pair_uuid = #{pairUuid}")
    int delete(@Param("pairUuid") @NotNull UUID pairUuid);
}
