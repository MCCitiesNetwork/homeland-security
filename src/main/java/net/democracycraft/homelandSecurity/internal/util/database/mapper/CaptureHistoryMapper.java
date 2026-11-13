package net.democracycraft.homelandSecurity.internal.util.database.mapper;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.UUID;

/**
 * {@code capture_history}.
 */
public interface CaptureHistoryMapper {

    /** Writes the capture, replacing every column of one already stored under its id. */
    @Insert("""
            INSERT INTO `capture_history` (`capture_uuid`, `criminal_unique_identifier`, `captured_at_epoch_ms`,
                `wanted_level_at_capture`, `captured_by_unique_identifier`, `metadata`)
            VALUES (#{captureUuid}, #{criminalUniqueIdentifier}, #{capturedAtEpochMs}, #{wantedLevelAtCapture},
                #{capturedByUniqueIdentifier}, #{metadata})
            ON DUPLICATE KEY UPDATE
                `criminal_unique_identifier` = VALUES(`criminal_unique_identifier`),
                `captured_at_epoch_ms` = VALUES(`captured_at_epoch_ms`),
                `wanted_level_at_capture` = VALUES(`wanted_level_at_capture`),
                `captured_by_unique_identifier` = VALUES(`captured_by_unique_identifier`),
                `metadata` = VALUES(`metadata`)
            """)
    void upsert(@NotNull CaptureHistoryRow row);

    @Select("""
            SELECT `capture_uuid`, `criminal_unique_identifier`, `captured_at_epoch_ms`, `wanted_level_at_capture`,
                `captured_by_unique_identifier`, `metadata`
            FROM `capture_history`
            WHERE `criminal_unique_identifier` = #{criminal}
            """)
    @NotNull List<CaptureHistoryRow> selectByCriminal(@Param("criminal") @NotNull UUID criminal);

    @Delete("DELETE FROM `capture_history` WHERE `capture_uuid` = #{capture}")
    int delete(@Param("capture") @NotNull UUID capture);
}
