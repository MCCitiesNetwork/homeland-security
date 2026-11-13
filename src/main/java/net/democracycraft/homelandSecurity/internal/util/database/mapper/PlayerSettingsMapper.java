package net.democracycraft.homelandSecurity.internal.util.database.mapper;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * Reads and writes {@code player_settings}.
 */
public interface PlayerSettingsMapper {

    @Select("""
            SELECT player_unique_identifier, performance_mode, consent_to_kills
            FROM player_settings
            WHERE player_unique_identifier = #{player}
            """)
    @Nullable PlayerSettingsRow select(@Param("player") @NotNull UUID player);

    /** Writes the whole row. A row already stored for the player has every column replaced. */
    @Insert("""
            INSERT INTO player_settings (player_unique_identifier, performance_mode, consent_to_kills)
            VALUES (#{playerUniqueIdentifier}, #{performanceMode}, #{consentToKills})
            ON DUPLICATE KEY UPDATE
                performance_mode = VALUES(performance_mode),
                consent_to_kills = VALUES(consent_to_kills)
            """)
    void upsert(@NotNull PlayerSettingsRow row);
}
