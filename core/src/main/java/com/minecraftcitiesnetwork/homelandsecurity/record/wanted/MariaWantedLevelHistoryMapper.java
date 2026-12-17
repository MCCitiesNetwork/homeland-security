package com.minecraftcitiesnetwork.homelandsecurity.record.wanted;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.apache.ibatis.annotations.Arg;
import org.apache.ibatis.annotations.ConstructorArgs;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.jetbrains.annotations.NotNull;

/**
 * {@link WantedLevelHistoryMapper} for MariaDB and MySQL.
 */
public interface MariaWantedLevelHistoryMapper extends WantedLevelHistoryMapper {

    /**
     * Every column of an entry, in one place. A column added to the row and missed in one of the
     * selects fails only that query, the first time it runs.
     */
    @NotNull String SELECT_ENTRIES = """
            SELECT `changeUuid`, `criminalUniqueIdentifier`, `changedAtEpochMs`, `previousWantedLevel`,
                `newWantedLevel`, `actorIdentifier`, `reason`, `investigationUniqueIdentifier`, `metadata`,
                `sentenceMinutes`, `removesChangeUuid`, `fineCents`,
                `judgedWindowMs`, `judgedShare`, `judgedDefendOthers`, `judgedStepInGraceMs`, `victimUniqueIdentifier`
            FROM `WantedLevelHistory`
            """;

    @Override
    @Insert("""
            INSERT INTO `WantedLevelHistory` (`changeUuid`, `criminalUniqueIdentifier`, `changedAtEpochMs`,
                `previousWantedLevel`, `newWantedLevel`, `actorIdentifier`, `reason`,
                `investigationUniqueIdentifier`, `metadata`, `sentenceMinutes`, `removesChangeUuid`, `fineCents`,
                `judgedWindowMs`, `judgedShare`, `judgedDefendOthers`, `judgedStepInGraceMs`, `victimUniqueIdentifier`)
            VALUES (#{entity.changeUuid}, #{entity.criminalUniqueIdentifier}, #{entity.changedAtEpochMs}, #{entity.previousWantedLevel},
                #{entity.newWantedLevel}, #{entity.actorIdentifier}, #{entity.reason}, #{entity.investigationUniqueIdentifier}, #{entity.metadata},
                #{entity.sentenceMinutes}, #{entity.removesChangeUuid}, #{entity.fineCents},
                #{entity.judgedWindowMs}, #{entity.judgedShare}, #{entity.judgedDefendOthers}, #{entity.judgedStepInGraceMs}, #{entity.victimUniqueIdentifier})
            ON DUPLICATE KEY UPDATE
                `criminalUniqueIdentifier` = VALUES(`criminalUniqueIdentifier`),
                `changedAtEpochMs` = VALUES(`changedAtEpochMs`),
                `previousWantedLevel` = VALUES(`previousWantedLevel`),
                `newWantedLevel` = VALUES(`newWantedLevel`),
                `actorIdentifier` = VALUES(`actorIdentifier`),
                `reason` = VALUES(`reason`),
                `investigationUniqueIdentifier` = VALUES(`investigationUniqueIdentifier`),
                `metadata` = VALUES(`metadata`),
                `sentenceMinutes` = VALUES(`sentenceMinutes`),
                `removesChangeUuid` = VALUES(`removesChangeUuid`),
                `fineCents` = VALUES(`fineCents`),
                `judgedWindowMs` = VALUES(`judgedWindowMs`),
                `judgedShare` = VALUES(`judgedShare`),
                `judgedDefendOthers` = VALUES(`judgedDefendOthers`),
                `judgedStepInGraceMs` = VALUES(`judgedStepInGraceMs`),
                `victimUniqueIdentifier` = VALUES(`victimUniqueIdentifier`)
            """)
    void upsert(@Param("entity") @NotNull WantedLevelHistoryEntity entity);

    @Override
    @Select(SELECT_ENTRIES + """
            WHERE `criminalUniqueIdentifier` = #{criminal}
            """)
    @ConstructorArgs({
            @Arg(column = "changeUuid", javaType = UUID.class),
            @Arg(column = "criminalUniqueIdentifier", javaType = UUID.class),
            @Arg(column = "changedAtEpochMs", javaType = long.class),
            @Arg(column = "previousWantedLevel", javaType = int.class),
            @Arg(column = "newWantedLevel", javaType = int.class),
            @Arg(column = "actorIdentifier", javaType = String.class),
            @Arg(column = "reason", javaType = String.class),
            @Arg(column = "investigationUniqueIdentifier", javaType = UUID.class),
            @Arg(column = "metadata", javaType = String.class),
            @Arg(column = "sentenceMinutes", javaType = Integer.class),
            @Arg(column = "removesChangeUuid", javaType = UUID.class),
            @Arg(column = "fineCents", javaType = Long.class),
            @Arg(column = "judgedWindowMs", javaType = Long.class),
            @Arg(column = "judgedShare", javaType = Double.class),
            @Arg(column = "judgedDefendOthers", javaType = Boolean.class),
            @Arg(column = "judgedStepInGraceMs", javaType = Long.class),
            @Arg(column = "victimUniqueIdentifier", javaType = UUID.class)
    })
    @NotNull List<WantedLevelHistoryEntity> selectByCriminal(@Param("criminal") @NotNull UUID criminal);

    @Override
    @Select("<script>" + SELECT_ENTRIES + """
            WHERE `criminalUniqueIdentifier` IN
            <foreach item="criminal" collection="criminals" open="(" separator="," close=")">#{criminal}</foreach>
            </script>
            """)
    @ConstructorArgs({
            @Arg(column = "changeUuid", javaType = UUID.class),
            @Arg(column = "criminalUniqueIdentifier", javaType = UUID.class),
            @Arg(column = "changedAtEpochMs", javaType = long.class),
            @Arg(column = "previousWantedLevel", javaType = int.class),
            @Arg(column = "newWantedLevel", javaType = int.class),
            @Arg(column = "actorIdentifier", javaType = String.class),
            @Arg(column = "reason", javaType = String.class),
            @Arg(column = "investigationUniqueIdentifier", javaType = UUID.class),
            @Arg(column = "metadata", javaType = String.class),
            @Arg(column = "sentenceMinutes", javaType = Integer.class),
            @Arg(column = "removesChangeUuid", javaType = UUID.class),
            @Arg(column = "fineCents", javaType = Long.class),
            @Arg(column = "judgedWindowMs", javaType = Long.class),
            @Arg(column = "judgedShare", javaType = Double.class),
            @Arg(column = "judgedDefendOthers", javaType = Boolean.class),
            @Arg(column = "judgedStepInGraceMs", javaType = Long.class),
            @Arg(column = "victimUniqueIdentifier", javaType = UUID.class)
    })
    @NotNull List<WantedLevelHistoryEntity> selectByCriminals(@Param("criminals") @NotNull Collection<UUID> criminals);

    @Override
    @Select(SELECT_ENTRIES + """
            WHERE `investigationUniqueIdentifier` = #{investigation}
            """)
    @ConstructorArgs({
            @Arg(column = "changeUuid", javaType = UUID.class),
            @Arg(column = "criminalUniqueIdentifier", javaType = UUID.class),
            @Arg(column = "changedAtEpochMs", javaType = long.class),
            @Arg(column = "previousWantedLevel", javaType = int.class),
            @Arg(column = "newWantedLevel", javaType = int.class),
            @Arg(column = "actorIdentifier", javaType = String.class),
            @Arg(column = "reason", javaType = String.class),
            @Arg(column = "investigationUniqueIdentifier", javaType = UUID.class),
            @Arg(column = "metadata", javaType = String.class),
            @Arg(column = "sentenceMinutes", javaType = Integer.class),
            @Arg(column = "removesChangeUuid", javaType = UUID.class),
            @Arg(column = "fineCents", javaType = Long.class),
            @Arg(column = "judgedWindowMs", javaType = Long.class),
            @Arg(column = "judgedShare", javaType = Double.class),
            @Arg(column = "judgedDefendOthers", javaType = Boolean.class),
            @Arg(column = "judgedStepInGraceMs", javaType = Long.class),
            @Arg(column = "victimUniqueIdentifier", javaType = UUID.class)
    })
    @NotNull List<WantedLevelHistoryEntity> selectByInvestigation(@Param("investigation") @NotNull UUID investigation);

    @Override
    @Select(SELECT_ENTRIES + """
            WHERE `investigationUniqueIdentifier` IS NOT NULL
            """)
    @ConstructorArgs({
            @Arg(column = "changeUuid", javaType = UUID.class),
            @Arg(column = "criminalUniqueIdentifier", javaType = UUID.class),
            @Arg(column = "changedAtEpochMs", javaType = long.class),
            @Arg(column = "previousWantedLevel", javaType = int.class),
            @Arg(column = "newWantedLevel", javaType = int.class),
            @Arg(column = "actorIdentifier", javaType = String.class),
            @Arg(column = "reason", javaType = String.class),
            @Arg(column = "investigationUniqueIdentifier", javaType = UUID.class),
            @Arg(column = "metadata", javaType = String.class),
            @Arg(column = "sentenceMinutes", javaType = Integer.class),
            @Arg(column = "removesChangeUuid", javaType = UUID.class),
            @Arg(column = "fineCents", javaType = Long.class),
            @Arg(column = "judgedWindowMs", javaType = Long.class),
            @Arg(column = "judgedShare", javaType = Double.class),
            @Arg(column = "judgedDefendOthers", javaType = Boolean.class),
            @Arg(column = "judgedStepInGraceMs", javaType = Long.class),
            @Arg(column = "victimUniqueIdentifier", javaType = UUID.class)
    })
    @NotNull List<WantedLevelHistoryEntity> selectFiledUnderCases();

    @Override
    @Select("""
            SELECT DISTINCT `metadata` FROM `WantedLevelHistory`
            WHERE `metadata` LIKE 'Victim: %' AND `victimUniqueIdentifier` IS NULL
            """)
    @NotNull List<String> selectVictimNotes();

    @Override
    @Update("""
            UPDATE `WantedLevelHistory`
            SET `victimUniqueIdentifier` = #{victim}, `metadata` = #{name}
            WHERE `metadata` = #{note} AND `victimUniqueIdentifier` IS NULL
            """)
    int fillVictim(@Param("note") @NotNull String note, @Param("name") @NotNull String name,
                   @Param("victim") @NotNull UUID victim);

    @Override
    @Delete("""
            <script>
            DELETE FROM `WantedLevelHistory`
            WHERE `changeUuid` IN
            <foreach item="change" collection="changes" open="(" separator="," close=")">#{change}</foreach>
            </script>
            """)
    int deleteByChanges(@Param("changes") @NotNull Collection<UUID> changes);
}
