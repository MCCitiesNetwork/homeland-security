package net.democracycraft.homelandSecurity.internal.util.database.mapper;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.UUID;

/**
 * Reads and writes {@code player_kill_totals}.
 */
public interface PlayerKillTotalMapper {

    @Select("""
            SELECT killer_unique_identifier, kill_count, last_decay_at_epoch_ms
            FROM player_kill_totals
            """)
    @NotNull List<PlayerKillTotalRow> selectAll();

    /** Writes the whole row. A row already stored for the killer has every column replaced. */
    @Insert("""
            INSERT INTO player_kill_totals (killer_unique_identifier, kill_count, last_decay_at_epoch_ms)
            VALUES (#{killerUniqueIdentifier}, #{killCount}, #{lastDecayAtEpochMs})
            ON DUPLICATE KEY UPDATE
                kill_count = VALUES(kill_count),
                last_decay_at_epoch_ms = VALUES(last_decay_at_epoch_ms)
            """)
    void upsert(@NotNull PlayerKillTotalRow row);

    @Delete("DELETE FROM player_kill_totals WHERE killer_unique_identifier = #{killer}")
    int delete(@Param("killer") @NotNull UUID killer);
}
