package com.minecraftcitiesnetwork.homelandsecurity.investigation.progress;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.apache.ibatis.annotations.Arg;
import org.apache.ibatis.annotations.ConstructorArgs;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.jetbrains.annotations.NotNull;

/**
 * {@link InvestigationProgressSessionMapper} for MariaDB and MySQL.
 */
public interface MariaInvestigationProgressSessionMapper extends InvestigationProgressSessionMapper {

    @Override
    @Insert("""
            INSERT INTO `InvestigationProgressSession` (`sessionId`, `investigationId`, `detectiveId`, `points`,
                `cluesFound`, `status`, `startedAtEpochMs`, `updatedAtEpochMs`, `endedAtEpochMs`)
            VALUES (#{entity.sessionId}, #{entity.investigationId}, #{entity.detectiveId}, #{entity.points}, #{entity.cluesFound}, #{entity.status},
                #{entity.startedAtEpochMs}, #{entity.updatedAtEpochMs}, #{entity.endedAtEpochMs})
            ON DUPLICATE KEY UPDATE
                `investigationId` = VALUES(`investigationId`),
                `detectiveId` = VALUES(`detectiveId`),
                `points` = VALUES(`points`),
                `cluesFound` = VALUES(`cluesFound`),
                `status` = VALUES(`status`),
                `startedAtEpochMs` = VALUES(`startedAtEpochMs`),
                `updatedAtEpochMs` = VALUES(`updatedAtEpochMs`),
                `endedAtEpochMs` = VALUES(`endedAtEpochMs`)
            """)
    void upsert(@Param("entity") @NotNull InvestigationProgressSessionEntity entity);

    @Override
    @Select("""
            SELECT `sessionId`, `investigationId`, `detectiveId`, `points`, `cluesFound`, `status`,
                `startedAtEpochMs`, `updatedAtEpochMs`, `endedAtEpochMs`
            FROM `InvestigationProgressSession`
            WHERE `sessionId` = #{session}
            """)
    @ConstructorArgs({
            @Arg(column = "sessionId", javaType = UUID.class),
            @Arg(column = "investigationId", javaType = UUID.class),
            @Arg(column = "detectiveId", javaType = UUID.class),
            @Arg(column = "points", javaType = int.class),
            @Arg(column = "cluesFound", javaType = int.class),
            @Arg(column = "status", javaType = String.class),
            @Arg(column = "startedAtEpochMs", javaType = long.class),
            @Arg(column = "updatedAtEpochMs", javaType = long.class),
            @Arg(column = "endedAtEpochMs", javaType = Long.class)
    })
    @NotNull Optional<InvestigationProgressSessionEntity> select(@Param("session") @NotNull UUID session);

    @Override
    @Select("""
            SELECT `sessionId`, `investigationId`, `detectiveId`, `points`, `cluesFound`, `status`,
                `startedAtEpochMs`, `updatedAtEpochMs`, `endedAtEpochMs`
            FROM `InvestigationProgressSession`
            WHERE `investigationId` = #{investigation}
            """)
    @ConstructorArgs({
            @Arg(column = "sessionId", javaType = UUID.class),
            @Arg(column = "investigationId", javaType = UUID.class),
            @Arg(column = "detectiveId", javaType = UUID.class),
            @Arg(column = "points", javaType = int.class),
            @Arg(column = "cluesFound", javaType = int.class),
            @Arg(column = "status", javaType = String.class),
            @Arg(column = "startedAtEpochMs", javaType = long.class),
            @Arg(column = "updatedAtEpochMs", javaType = long.class),
            @Arg(column = "endedAtEpochMs", javaType = Long.class)
    })
    @NotNull List<InvestigationProgressSessionEntity> selectByInvestigation(@Param("investigation") @NotNull UUID investigation);

    @Override
    @Select("""
            <script>
            SELECT `sessionId`, `investigationId`, `detectiveId`, `points`, `cluesFound`, `status`,
                `startedAtEpochMs`, `updatedAtEpochMs`, `endedAtEpochMs`
            FROM `InvestigationProgressSession`
            WHERE `investigationId` IN
            <foreach item="investigation" collection="investigations" open="(" separator="," close=")">#{investigation}</foreach>
            </script>
            """)
    @ConstructorArgs({
            @Arg(column = "sessionId", javaType = UUID.class),
            @Arg(column = "investigationId", javaType = UUID.class),
            @Arg(column = "detectiveId", javaType = UUID.class),
            @Arg(column = "points", javaType = int.class),
            @Arg(column = "cluesFound", javaType = int.class),
            @Arg(column = "status", javaType = String.class),
            @Arg(column = "startedAtEpochMs", javaType = long.class),
            @Arg(column = "updatedAtEpochMs", javaType = long.class),
            @Arg(column = "endedAtEpochMs", javaType = Long.class)
    })
    @NotNull List<InvestigationProgressSessionEntity> selectByInvestigations(
            @Param("investigations") @NotNull Collection<UUID> investigations);

    @Override
    @Select("""
            <script>
            SELECT `sessionId`, `investigationId`, `detectiveId`, `points`, `cluesFound`, `status`,
                `startedAtEpochMs`, `updatedAtEpochMs`, `endedAtEpochMs`
            FROM `InvestigationProgressSession`
            WHERE `investigationId` IN
            <foreach item="investigation" collection="investigations" open="(" separator="," close=")">#{investigation}</foreach>
              AND CAST(`status` AS BINARY) NOT IN ('COMPLETED', 'CANCELLED', 'TIMED_OUT')
            </script>
            """)
    @ConstructorArgs({
            @Arg(column = "sessionId", javaType = UUID.class),
            @Arg(column = "investigationId", javaType = UUID.class),
            @Arg(column = "detectiveId", javaType = UUID.class),
            @Arg(column = "points", javaType = int.class),
            @Arg(column = "cluesFound", javaType = int.class),
            @Arg(column = "status", javaType = String.class),
            @Arg(column = "startedAtEpochMs", javaType = long.class),
            @Arg(column = "updatedAtEpochMs", javaType = long.class),
            @Arg(column = "endedAtEpochMs", javaType = Long.class)
    })
    @NotNull List<InvestigationProgressSessionEntity> selectActiveByInvestigations(
            @Param("investigations") @NotNull Collection<UUID> investigations);

    @Override
    @Delete("""
            DELETE
            FROM `InvestigationProgressSession`
            WHERE `sessionId` = #{session}
            """)
    int delete(@Param("session") @NotNull UUID session);

    @Override
    @Delete("""
            DELETE
            FROM `InvestigationProgressSession`
            WHERE `investigationId` = #{investigation}
            """)
    int deleteByInvestigation(@Param("investigation") @NotNull UUID investigation);
}
