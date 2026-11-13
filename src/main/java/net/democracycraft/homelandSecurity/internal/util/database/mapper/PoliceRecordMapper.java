package net.democracycraft.homelandSecurity.internal.util.database.mapper;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * {@code police_records}.
 */
public interface PoliceRecordMapper {

    /** Writes the record, replacing the one already stored for the player. */
    @Insert("""
            INSERT INTO `police_records` (`player_unique_identifier`, `created_at_epoch_ms`)
            VALUES (#{playerUniqueIdentifier}, #{createdAtEpochMs})
            ON DUPLICATE KEY UPDATE `created_at_epoch_ms` = VALUES(`created_at_epoch_ms`)
            """)
    void upsert(@NotNull PoliceRecordRow row);

    @Select("""
            SELECT `player_unique_identifier`, `created_at_epoch_ms`
            FROM `police_records`
            WHERE `player_unique_identifier` = #{player}
            """)
    @Nullable PoliceRecordRow select(@Param("player") @NotNull UUID player);
}
