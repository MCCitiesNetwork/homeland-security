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
 * {@code wanted_level_history}. Rows come back in the order the engine returns them, as they always
 * have: nothing here sorts.
 */
public interface WantedLevelHistoryMapper {

    /** Writes the entry, replacing every column of one already stored under its id. */
    @Insert("""
            INSERT INTO `wanted_level_history` (`change_uuid`, `criminal_unique_identifier`, `changed_at_epoch_ms`,
                `previous_wanted_level`, `new_wanted_level`, `actor_identifier`, `reason`,
                `investigation_unique_identifier`, `metadata`, `sentence_minutes`, `removes_change_uuid`, `fine_cents`)
            VALUES (#{changeUuid}, #{criminalUniqueIdentifier}, #{changedAtEpochMs}, #{previousWantedLevel},
                #{newWantedLevel}, #{actorIdentifier}, #{reason}, #{investigationUniqueIdentifier}, #{metadata},
                #{sentenceMinutes}, #{removesChangeUuid}, #{fineCents})
            ON DUPLICATE KEY UPDATE
                `criminal_unique_identifier` = VALUES(`criminal_unique_identifier`),
                `changed_at_epoch_ms` = VALUES(`changed_at_epoch_ms`),
                `previous_wanted_level` = VALUES(`previous_wanted_level`),
                `new_wanted_level` = VALUES(`new_wanted_level`),
                `actor_identifier` = VALUES(`actor_identifier`),
                `reason` = VALUES(`reason`),
                `investigation_unique_identifier` = VALUES(`investigation_unique_identifier`),
                `metadata` = VALUES(`metadata`),
                `sentence_minutes` = VALUES(`sentence_minutes`),
                `removes_change_uuid` = VALUES(`removes_change_uuid`),
                `fine_cents` = VALUES(`fine_cents`)
            """)
    void upsert(@NotNull WantedLevelHistoryRow row);

    @Select("""
            SELECT `change_uuid`, `criminal_unique_identifier`, `changed_at_epoch_ms`, `previous_wanted_level`,
                `new_wanted_level`, `actor_identifier`, `reason`, `investigation_unique_identifier`, `metadata`,
                `sentence_minutes`, `removes_change_uuid`, `fine_cents`
            FROM `wanted_level_history`
            WHERE `criminal_unique_identifier` = #{criminal}
            """)
    @NotNull List<WantedLevelHistoryRow> selectByCriminal(@Param("criminal") @NotNull UUID criminal);

    /** Every entry of these criminals, at most {@code SqlChunks.SIZE} of them per call. */
    @Select("""
            <script>
            SELECT `change_uuid`, `criminal_unique_identifier`, `changed_at_epoch_ms`, `previous_wanted_level`,
                `new_wanted_level`, `actor_identifier`, `reason`, `investigation_unique_identifier`, `metadata`,
                `sentence_minutes`, `removes_change_uuid`, `fine_cents`
            FROM `wanted_level_history`
            WHERE `criminal_unique_identifier` IN
            <foreach item="criminal" collection="criminals" open="(" separator="," close=")">#{criminal}</foreach>
            </script>
            """)
    @NotNull List<WantedLevelHistoryRow> selectByCriminals(@Param("criminals") @NotNull Collection<UUID> criminals);

    @Select("""
            SELECT `change_uuid`, `criminal_unique_identifier`, `changed_at_epoch_ms`, `previous_wanted_level`,
                `new_wanted_level`, `actor_identifier`, `reason`, `investigation_unique_identifier`, `metadata`,
                `sentence_minutes`, `removes_change_uuid`, `fine_cents`
            FROM `wanted_level_history`
            WHERE `investigation_unique_identifier` = #{investigation}
            """)
    @NotNull List<WantedLevelHistoryRow> selectByInvestigation(@Param("investigation") @NotNull UUID investigation);

    /** Deletes these entries, at most {@code SqlChunks.SIZE} of them per call. */
    @Delete("""
            <script>
            DELETE FROM `wanted_level_history`
            WHERE `change_uuid` IN
            <foreach item="change" collection="changes" open="(" separator="," close=")">#{change}</foreach>
            </script>
            """)
    int deleteByChanges(@Param("changes") @NotNull Collection<UUID> changes);
}
