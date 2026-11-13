package net.democracycraft.homelandSecurity.internal.util.database.mapper;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/**
 * {@code criminal_records}.
 */
public interface CriminalRecordMapper {

    /** Writes the record, replacing the one already stored for the player. */
    @Insert("""
            INSERT INTO `criminal_records` (`player_unique_identifier`, `wanted_level`, `created_at_epoch_ms`)
            VALUES (#{playerUniqueIdentifier}, #{wantedLevel}, #{createdAtEpochMs})
            ON DUPLICATE KEY UPDATE
                `wanted_level` = VALUES(`wanted_level`),
                `created_at_epoch_ms` = VALUES(`created_at_epoch_ms`)
            """)
    void upsert(@NotNull CriminalRecordRow row);

    @Select("""
            SELECT `player_unique_identifier`, `wanted_level`, `created_at_epoch_ms`
            FROM `criminal_records`
            WHERE `player_unique_identifier` = #{player}
            """)
    @Nullable CriminalRecordRow select(@Param("player") @NotNull UUID player);

    /** Every record whose stored wanted level is above zero. */
    @Select("""
            SELECT `player_unique_identifier`, `wanted_level`, `created_at_epoch_ms`
            FROM `criminal_records`
            WHERE `wanted_level` > 0
            """)
    @NotNull List<CriminalRecordRow> selectWanted();
}
