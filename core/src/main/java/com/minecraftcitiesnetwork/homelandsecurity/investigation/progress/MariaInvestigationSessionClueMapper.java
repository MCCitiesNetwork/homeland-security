package com.minecraftcitiesnetwork.homelandsecurity.investigation.progress;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.apache.ibatis.annotations.Arg;
import org.apache.ibatis.annotations.ConstructorArgs;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.jetbrains.annotations.NotNull;

/**
 * {@link InvestigationSessionClueMapper} for MariaDB and MySQL.
 */
public interface MariaInvestigationSessionClueMapper extends InvestigationSessionClueMapper {

    @Override
    @Insert("""
            INSERT INTO `InvestigationSessionClue`
                (`entryId`, `sessionId`, `clueId`, `discoveryType`, `discoveredAtEpochMs`)
            VALUES (#{entity.entryId}, #{entity.sessionId}, #{entity.clueId}, #{entity.discoveryType}, #{entity.discoveredAtEpochMs})
            """)
    void insert(@Param("entity") @NotNull InvestigationSessionClueEntity entity);

    @Override
    @Select("""
            SELECT `entryId`, `sessionId`, `clueId`, `discoveryType`, `discoveredAtEpochMs`
            FROM `InvestigationSessionClue`
            WHERE `sessionId` = #{session}
            """)
    @ConstructorArgs({
            @Arg(column = "entryId", javaType = UUID.class),
            @Arg(column = "sessionId", javaType = UUID.class),
            @Arg(column = "clueId", javaType = UUID.class),
            @Arg(column = "discoveryType", javaType = String.class),
            @Arg(column = "discoveredAtEpochMs", javaType = long.class)
    })
    @NotNull List<InvestigationSessionClueEntity> selectBySession(@Param("session") @NotNull UUID session);

    @Override
    @Select("""
            <script>
            SELECT `entryId`, `sessionId`, `clueId`, `discoveryType`, `discoveredAtEpochMs`
            FROM `InvestigationSessionClue`
            WHERE `sessionId` IN
            <foreach item="session" collection="sessions" open="(" separator="," close=")">#{session}</foreach>
            </script>
            """)
    @ConstructorArgs({
            @Arg(column = "entryId", javaType = UUID.class),
            @Arg(column = "sessionId", javaType = UUID.class),
            @Arg(column = "clueId", javaType = UUID.class),
            @Arg(column = "discoveryType", javaType = String.class),
            @Arg(column = "discoveredAtEpochMs", javaType = long.class)
    })
    @NotNull List<InvestigationSessionClueEntity> selectBySessions(@Param("sessions") @NotNull Collection<UUID> sessions);

    @Override
    @Select("""
            SELECT EXISTS (
                SELECT 1 FROM `InvestigationSessionClue`
                WHERE `sessionId` = #{session} AND `clueId` = #{clue}
                  AND CAST(`discoveryType` AS BINARY) = #{type}
            )
            """)
    boolean exists(@Param("session") @NotNull UUID session,
                   @Param("clue") @NotNull UUID clue,
                   @Param("type") @NotNull String type);

    @Override
    @Delete("""
            DELETE
            FROM `InvestigationSessionClue`
            WHERE `sessionId` = #{session}
            """)
    int deleteBySession(@Param("session") @NotNull UUID session);

    @Override
    @Delete("""
            DELETE
            FROM `InvestigationSessionClue`
            WHERE `entryId` = #{entry}
            """)
    int deleteEntry(@Param("entry") @NotNull UUID entry);

    @Override
    @Delete("""
            DELETE clue FROM `InvestigationSessionClue` clue
            JOIN `InvestigationProgressSession` progress ON progress.`sessionId` = clue.`sessionId`
            WHERE progress.`investigationId` = #{investigation}
            """)
    int deleteByInvestigation(@Param("investigation") @NotNull UUID investigation);
}
