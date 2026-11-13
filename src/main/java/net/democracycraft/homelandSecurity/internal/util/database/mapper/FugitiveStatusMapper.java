package net.democracycraft.homelandSecurity.internal.util.database.mapper;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * Reads and writes {@code fugitive_status}.
 */
public interface FugitiveStatusMapper {

    @Select("""
            SELECT player_unique_identifier, time_as_fugitive, is_fugitive
            FROM fugitive_status
            WHERE player_unique_identifier = #{player}
            """)
    @Nullable FugitiveStatusRow select(@Param("player") @NotNull UUID player);

    /** Writes the whole row. A row already stored for the player has every column replaced. */
    @Insert("""
            INSERT INTO fugitive_status (player_unique_identifier, time_as_fugitive, is_fugitive)
            VALUES (#{playerUniqueIdentifier}, #{timeAsFugitive}, #{isFugitive})
            ON DUPLICATE KEY UPDATE
                time_as_fugitive = VALUES(time_as_fugitive),
                is_fugitive = VALUES(is_fugitive)
            """)
    void upsert(@NotNull FugitiveStatusRow row);
}
