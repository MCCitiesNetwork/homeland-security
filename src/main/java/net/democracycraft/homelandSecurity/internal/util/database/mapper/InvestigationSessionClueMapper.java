package net.democracycraft.homelandSecurity.internal.util.database.mapper;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

/**
 * {@code investigation_session_clues}. Every entry is written under a fresh id, so it is only ever
 * inserted.
 */
public interface InvestigationSessionClueMapper {

    @Insert("""
            INSERT INTO `investigation_session_clues`
                (`entry_id`, `session_id`, `clue_id`, `discovery_type`, `discovered_at_epoch_ms`)
            VALUES (#{entryId}, #{sessionId}, #{clueId}, #{discoveryType}, #{discoveredAtEpochMs})
            """)
    void insert(@NotNull InvestigationSessionClueRow row);

    @Select("""
            SELECT `entry_id`, `session_id`, `clue_id`, `discovery_type`, `discovered_at_epoch_ms`
            FROM `investigation_session_clues`
            WHERE `session_id` = #{session}
            """)
    @NotNull List<InvestigationSessionClueRow> selectBySession(@Param("session") @NotNull UUID session);

    /** Every entry of these sessions, at most {@code SqlChunks.SIZE} of them per call. */
    @Select("""
            <script>
            SELECT `entry_id`, `session_id`, `clue_id`, `discovery_type`, `discovered_at_epoch_ms`
            FROM `investigation_session_clues`
            WHERE `session_id` IN
            <foreach item="session" collection="sessions" open="(" separator="," close=")">#{session}</foreach>
            </script>
            """)
    @NotNull List<InvestigationSessionClueRow> selectBySessions(@Param("sessions") @NotNull Collection<UUID> sessions);

    /**
     * Whether the session already has this clue under this discovery type. The type is compared
     * as bytes, as the stored value always was compared to it.
     */
    @Select("""
            SELECT EXISTS (
                SELECT 1 FROM `investigation_session_clues`
                WHERE `session_id` = #{session} AND `clue_id` = #{clue}
                  AND CAST(`discovery_type` AS BINARY) = #{type}
            )
            """)
    boolean exists(@Param("session") @NotNull UUID session,
                   @Param("clue") @NotNull UUID clue,
                   @Param("type") @NotNull String type);

    @Delete("DELETE FROM `investigation_session_clues` WHERE `session_id` = #{session}")
    int deleteBySession(@Param("session") @NotNull UUID session);

    /** Deletes the entries of every session of the case. */
    @Delete("""
            DELETE clue FROM `investigation_session_clues` clue
            JOIN `investigation_progress_sessions` progress ON progress.`session_id` = clue.`session_id`
            WHERE progress.`investigation_id` = #{investigation}
            """)
    int deleteByInvestigation(@Param("investigation") @NotNull UUID investigation);
}
