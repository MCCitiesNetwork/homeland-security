package net.democracycraft.homelandSecurity.internal.util.database.mapper;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * The {@code replay_sessions} table, one row per viewer.
 */
public interface ReplaySessionMapper {

    /** Inserts the session, or overwrites every column of the one this viewer already has. */
    @Insert("""
            INSERT INTO `replay_sessions`
                (`viewer_unique_identifier`, `investigation_unique_identifier`, `world_unique_identifier`,
                 `x`, `y`, `z`, `yaw`, `pitch`, `original_gamemode`, `started_at_epoch_ms`)
            VALUES (#{viewerUniqueIdentifier}, #{investigationUniqueIdentifier}, #{worldUniqueIdentifier},
                    #{x}, #{y}, #{z}, #{yaw}, #{pitch}, #{originalGamemode}, #{startedAtEpochMs})
            ON DUPLICATE KEY UPDATE
                `investigation_unique_identifier` = VALUES(`investigation_unique_identifier`),
                `world_unique_identifier` = VALUES(`world_unique_identifier`),
                `x` = VALUES(`x`),
                `y` = VALUES(`y`),
                `z` = VALUES(`z`),
                `yaw` = VALUES(`yaw`),
                `pitch` = VALUES(`pitch`),
                `original_gamemode` = VALUES(`original_gamemode`),
                `started_at_epoch_ms` = VALUES(`started_at_epoch_ms`)
            """)
    void upsert(@NotNull ReplaySessionRow row);

    @Select("""
            SELECT `viewer_unique_identifier`, `investigation_unique_identifier`, `world_unique_identifier`,
                   `x`, `y`, `z`, `yaw`, `pitch`, `original_gamemode`, `started_at_epoch_ms`
            FROM `replay_sessions`
            WHERE `viewer_unique_identifier` = #{viewer}
            """)
    @Nullable ReplaySessionRow selectByViewer(@Param("viewer") @NotNull UUID viewer);

    @Delete("DELETE FROM `replay_sessions` WHERE `viewer_unique_identifier` = #{viewer}")
    void deleteByViewer(@Param("viewer") @NotNull UUID viewer);
}
