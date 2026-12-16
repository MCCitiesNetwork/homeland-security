package com.minecraftcitiesnetwork.homelandsecurity.investigation.progress;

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
 * {@link InvestigationSessionAwardMapper} for MariaDB and MySQL.
 */
public interface MariaInvestigationSessionAwardMapper extends InvestigationSessionAwardMapper {

    @Override
    @Insert("""
            INSERT INTO `InvestigationSessionAward`
                (`awardId`, `sessionId`, `amount`, `reason`, `awardedAtEpochMs`)
            VALUES (#{entity.awardId}, #{entity.sessionId}, #{entity.amount}, #{entity.reason}, #{entity.awardedAtEpochMs})
            """)
    void insert(@Param("entity") @NotNull InvestigationSessionAwardEntity entity);

    @Override
    @Select("""
            SELECT `awardId`, `sessionId`, `amount`, `reason`, `awardedAtEpochMs`
            FROM `InvestigationSessionAward`
            WHERE `sessionId` = #{session}
            """)
    @ConstructorArgs({
            @Arg(column = "awardId", javaType = UUID.class),
            @Arg(column = "sessionId", javaType = UUID.class),
            @Arg(column = "amount", javaType = int.class),
            @Arg(column = "reason", javaType = String.class),
            @Arg(column = "awardedAtEpochMs", javaType = long.class)
    })
    @NotNull List<InvestigationSessionAwardEntity> selectBySession(@Param("session") @NotNull UUID session);

    @Override
    @Delete("""
            DELETE
            FROM `InvestigationSessionAward`
            WHERE `sessionId` = #{session}
            """)
    int deleteBySession(@Param("session") @NotNull UUID session);

    @Override
    @Delete("""
            DELETE award FROM `InvestigationSessionAward` award
            JOIN `InvestigationProgressSession` progress ON progress.`sessionId` = award.`sessionId`
            WHERE progress.`investigationId` = #{investigation}
            """)
    int deleteByInvestigation(@Param("investigation") @NotNull UUID investigation);
}
