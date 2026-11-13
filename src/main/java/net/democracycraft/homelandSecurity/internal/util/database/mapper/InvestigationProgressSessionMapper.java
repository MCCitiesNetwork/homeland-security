package net.democracycraft.homelandSecurity.internal.util.database.mapper;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

/**
 * {@code investigation_progress_sessions}.
 */
public interface InvestigationProgressSessionMapper {

    /** Writes the session in one statement, replacing every column of one already stored. */
    @Insert("""
            INSERT INTO `investigation_progress_sessions` (`session_id`, `investigation_id`, `detective_id`, `points`,
                `clues_found`, `status`, `started_at_epoch_ms`, `updated_at_epoch_ms`, `ended_at_epoch_ms`)
            VALUES (#{sessionId}, #{investigationId}, #{detectiveId}, #{points}, #{cluesFound}, #{status},
                #{startedAtEpochMs}, #{updatedAtEpochMs}, #{endedAtEpochMs})
            ON DUPLICATE KEY UPDATE
                `investigation_id` = VALUES(`investigation_id`),
                `detective_id` = VALUES(`detective_id`),
                `points` = VALUES(`points`),
                `clues_found` = VALUES(`clues_found`),
                `status` = VALUES(`status`),
                `started_at_epoch_ms` = VALUES(`started_at_epoch_ms`),
                `updated_at_epoch_ms` = VALUES(`updated_at_epoch_ms`),
                `ended_at_epoch_ms` = VALUES(`ended_at_epoch_ms`)
            """)
    void upsert(@NotNull InvestigationProgressSessionRow row);

    @Select("""
            SELECT `session_id`, `investigation_id`, `detective_id`, `points`, `clues_found`, `status`,
                `started_at_epoch_ms`, `updated_at_epoch_ms`, `ended_at_epoch_ms`
            FROM `investigation_progress_sessions`
            WHERE `session_id` = #{session}
            """)
    @Nullable InvestigationProgressSessionRow select(@Param("session") @NotNull UUID session);

    @Select("""
            SELECT `session_id`, `investigation_id`, `detective_id`, `points`, `clues_found`, `status`,
                `started_at_epoch_ms`, `updated_at_epoch_ms`, `ended_at_epoch_ms`
            FROM `investigation_progress_sessions`
            WHERE `investigation_id` = #{investigation}
            """)
    @NotNull List<InvestigationProgressSessionRow> selectByInvestigation(@Param("investigation") @NotNull UUID investigation);

    /** Every session of these cases, at most {@code SqlChunks.SIZE} of them per call. */
    @Select("""
            <script>
            SELECT `session_id`, `investigation_id`, `detective_id`, `points`, `clues_found`, `status`,
                `started_at_epoch_ms`, `updated_at_epoch_ms`, `ended_at_epoch_ms`
            FROM `investigation_progress_sessions`
            WHERE `investigation_id` IN
            <foreach item="investigation" collection="investigations" open="(" separator="," close=")">#{investigation}</foreach>
            </script>
            """)
    @NotNull List<InvestigationProgressSessionRow> selectByInvestigations(
            @Param("investigations") @NotNull Collection<UUID> investigations);

    /**
     * {@link #selectByInvestigations} without the sessions that have ended: a status of exactly
     * {@code COMPLETED}, {@code CANCELLED} or {@code TIMED_OUT}. Compared as bytes, so a status
     * differing from those only in case or trailing spaces stays in, as the manager would keep it.
     */
    @Select("""
            <script>
            SELECT `session_id`, `investigation_id`, `detective_id`, `points`, `clues_found`, `status`,
                `started_at_epoch_ms`, `updated_at_epoch_ms`, `ended_at_epoch_ms`
            FROM `investigation_progress_sessions`
            WHERE `investigation_id` IN
            <foreach item="investigation" collection="investigations" open="(" separator="," close=")">#{investigation}</foreach>
              AND CAST(`status` AS BINARY) NOT IN ('COMPLETED', 'CANCELLED', 'TIMED_OUT')
            </script>
            """)
    @NotNull List<InvestigationProgressSessionRow> selectActiveByInvestigations(
            @Param("investigations") @NotNull Collection<UUID> investigations);

    @Delete("DELETE FROM `investigation_progress_sessions` WHERE `session_id` = #{session}")
    int delete(@Param("session") @NotNull UUID session);

    @Delete("DELETE FROM `investigation_progress_sessions` WHERE `investigation_id` = #{investigation}")
    int deleteByInvestigation(@Param("investigation") @NotNull UUID investigation);
}
