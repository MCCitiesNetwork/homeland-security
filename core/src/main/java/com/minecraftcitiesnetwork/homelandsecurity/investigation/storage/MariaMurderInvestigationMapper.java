package com.minecraftcitiesnetwork.homelandsecurity.investigation.storage;

import java.util.List;
import java.util.UUID;
import org.apache.ibatis.annotations.Arg;
import org.apache.ibatis.annotations.ConstructorArgs;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.jetbrains.annotations.NotNull;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.CaseScope;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.LiveCases;

/**
 * {@link MurderInvestigationMapper} for MariaDB and MySQL.
 */
public interface MariaMurderInvestigationMapper extends MurderInvestigationMapper {

    @Override
    @Insert("""
            INSERT INTO `MurderInvestigation`
                (`investigationUniqueIdentifier`, `isSelfDefence`, `corpseClueInvestigationUuid`, `deathCause`)
            VALUES (#{entity.investigationUniqueIdentifier}, #{entity.selfDefence}, #{entity.corpseClueInvestigationUuid}, #{entity.deathCause})
            ON DUPLICATE KEY UPDATE `investigationUniqueIdentifier` = `investigationUniqueIdentifier`
            """)
    void insertIfAbsent(@Param("entity") @NotNull MurderInvestigationEntity entity);

    @NotNull String COLUMNS = """
            m.`investigationUniqueIdentifier`, m.`isSelfDefence` AS `selfDefence`,
            m.`corpseClueInvestigationUuid`, m.`deathCause`
            """;

    @Override
    @Select("<script>SELECT " + COLUMNS + """
             FROM `MurderInvestigation` m
            JOIN `Investigation` i ON i.`investigationUniqueIdentifier` = m.`investigationUniqueIdentifier`
            """ + LiveCases.IN_SCOPE + "</script>")
    @ConstructorArgs({
            @Arg(column = "investigationUniqueIdentifier", javaType = UUID.class),
            @Arg(column = "selfDefence", javaType = boolean.class),
            @Arg(column = "corpseClueInvestigationUuid", javaType = UUID.class),
            @Arg(column = "deathCause", javaType = String.class)
    })
    @NotNull List<MurderInvestigationEntity> selectIn(@Param("scope") @NotNull CaseScope scope);
}
