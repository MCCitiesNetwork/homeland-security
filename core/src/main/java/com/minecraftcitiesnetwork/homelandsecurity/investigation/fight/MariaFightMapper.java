package com.minecraftcitiesnetwork.homelandsecurity.investigation.fight;

import com.minecraftcitiesnetwork.homelandsecurity.investigation.CaseScope;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.LiveCases;

import java.util.List;
import java.util.UUID;
import org.apache.ibatis.annotations.Arg;
import org.apache.ibatis.annotations.ConstructorArgs;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.jetbrains.annotations.NotNull;

/**
 * {@link FightMapper} for MariaDB and MySQL.
 */
public interface MariaFightMapper extends FightMapper {

    @Override
    @Insert("""
            INSERT INTO `Fight`
                (`investigationUuid`, `fightUniqueIdentifier`, `fightStartEpochMs`, `fightEndEpochMs`)
            VALUES (#{entity.investigationUuid}, #{entity.fightUniqueIdentifier}, #{entity.fightStartEpochMs}, #{entity.fightEndEpochMs})
            ON DUPLICATE KEY UPDATE `fightUniqueIdentifier` = `fightUniqueIdentifier`
            """)
    void insertIfAbsent(@Param("entity") @NotNull FightEntity entity);

    @NotNull String COLUMNS = "f.`investigationUuid`, f.`fightUniqueIdentifier`, f.`fightStartEpochMs`, f.`fightEndEpochMs`";

    @Override
    @Select("<script>SELECT " + COLUMNS + """
             FROM `Fight` f
            JOIN `Investigation` i ON i.`investigationUniqueIdentifier` = f.`investigationUuid`
            """ + LiveCases.IN_SCOPE + """
            ORDER BY f.`investigationUuid`, f.`fightUniqueIdentifier`
            </script>""")
    @ConstructorArgs({
            @Arg(column = "investigationUuid", javaType = UUID.class),
            @Arg(column = "fightUniqueIdentifier", javaType = UUID.class),
            @Arg(column = "fightStartEpochMs", javaType = long.class),
            @Arg(column = "fightEndEpochMs", javaType = long.class)
    })
    @NotNull List<FightEntity> selectIn(@Param("scope") @NotNull CaseScope scope);
}
