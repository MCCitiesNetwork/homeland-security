package net.democracycraft.homelandSecurity.internal.util.database.mapper;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.UUID;

/**
 * {@code investigation_session_awards}. Every award is written under a fresh id, so it is only ever
 * inserted.
 */
public interface InvestigationSessionAwardMapper {

    @Insert("""
            INSERT INTO `investigation_session_awards`
                (`award_id`, `session_id`, `amount`, `reason`, `awarded_at_epoch_ms`)
            VALUES (#{awardId}, #{sessionId}, #{amount}, #{reason}, #{awardedAtEpochMs})
            """)
    void insert(@NotNull InvestigationSessionAwardRow row);

    @Select("""
            SELECT `award_id`, `session_id`, `amount`, `reason`, `awarded_at_epoch_ms`
            FROM `investigation_session_awards`
            WHERE `session_id` = #{session}
            """)
    @NotNull List<InvestigationSessionAwardRow> selectBySession(@Param("session") @NotNull UUID session);

    @Delete("DELETE FROM `investigation_session_awards` WHERE `session_id` = #{session}")
    int deleteBySession(@Param("session") @NotNull UUID session);

    /** Deletes the awards of every session of the case. */
    @Delete("""
            DELETE award FROM `investigation_session_awards` award
            JOIN `investigation_progress_sessions` progress ON progress.`session_id` = award.`session_id`
            WHERE progress.`investigation_id` = #{investigation}
            """)
    int deleteByInvestigation(@Param("investigation") @NotNull UUID investigation);
}
