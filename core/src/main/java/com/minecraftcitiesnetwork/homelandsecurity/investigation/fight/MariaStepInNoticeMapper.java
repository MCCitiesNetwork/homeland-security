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
 * {@link StepInNoticeMapper} for MariaDB and MySQL.
 */
public interface MariaStepInNoticeMapper extends StepInNoticeMapper {

    @Override
    @Insert("""
            INSERT INTO `StepInNotice`
                (`investigationUuid`, `attackerUuid`, `victimUuid`, `bystanderUuid`, `toldAtEpochMs`,
                 `attackerLife`, `victimLife`, `bystanderLife`)
            VALUES (#{entity.investigationUuid}, #{entity.attackerUuid}, #{entity.victimUuid}, #{entity.bystanderUuid}, #{entity.toldAtEpochMs},
                    #{entity.attackerLife}, #{entity.victimLife}, #{entity.bystanderLife})
            ON DUPLICATE KEY UPDATE `investigationUuid` = `investigationUuid`
            """)
    void insertIfAbsent(@Param("entity") @NotNull StepInNoticeEntity entity);

    @Override
    @Select("""
            <script>SELECT n.`investigationUuid`, n.`attackerUuid`, n.`victimUuid`, n.`bystanderUuid`,
                   n.`toldAtEpochMs`, n.`attackerLife`, n.`victimLife`, n.`bystanderLife`
            FROM `StepInNotice` n
            JOIN `Investigation` i ON i.`investigationUniqueIdentifier` = n.`investigationUuid`
            """ + LiveCases.IN_SCOPE + """
            ORDER BY n.`investigationUuid`, n.`toldAtEpochMs`, n.`attackerUuid`, n.`victimUuid`, n.`bystanderUuid`
            </script>""")
    @ConstructorArgs({
            @Arg(column = "investigationUuid", javaType = UUID.class),
            @Arg(column = "attackerUuid", javaType = UUID.class),
            @Arg(column = "victimUuid", javaType = UUID.class),
            @Arg(column = "bystanderUuid", javaType = UUID.class),
            @Arg(column = "toldAtEpochMs", javaType = long.class),
            @Arg(column = "attackerLife", javaType = Integer.class),
            @Arg(column = "victimLife", javaType = Integer.class),
            @Arg(column = "bystanderLife", javaType = Integer.class)
    })
    @NotNull List<StepInNoticeEntity> selectIn(@Param("scope") @NotNull CaseScope scope);
}
