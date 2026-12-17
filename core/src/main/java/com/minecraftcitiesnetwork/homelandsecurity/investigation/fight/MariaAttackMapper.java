package com.minecraftcitiesnetwork.homelandsecurity.investigation.fight;

import com.minecraftcitiesnetwork.homelandsecurity.investigation.CaseScope;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.LiveCases;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.apache.ibatis.annotations.Arg;
import org.apache.ibatis.annotations.ConstructorArgs;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.jetbrains.annotations.NotNull;

/**
 * {@link AttackMapper} for MariaDB and MySQL.
 */
public interface MariaAttackMapper extends AttackMapper {

    @NotNull String COLUMNS = """
            a.`uniqueIdentifier`, a.`investigationUuid`, a.`damageType`, a.`timestampEpochMs`, a.`victimUuid`,
            a.`world`, a.`attackXLocation`, a.`attackYLocation`, a.`attackZLocation`, a.`wasHit`, a.`damage`,
            a.`wasLethal`, a.`attackerUuid`, a.`damagerEntityType`, a.`weaponBytes`, a.`projectileBytes`,
            a.`distance`, a.`yaw`, a.`pitch`, a.`dealtOrder`, a.`answeringAttackerUuid`,
            a.`answeringVictimUuid`, a.`lawfulness`, a.`attackerLife`, a.`victimSideLife`
            """;

    @Override
    @Insert("""
            INSERT INTO `Attack`
                (`uniqueIdentifier`, `investigationUuid`, `damageType`, `timestampEpochMs`, `victimUuid`,
                 `world`, `attackXLocation`, `attackYLocation`, `attackZLocation`, `wasHit`, `damage`,
                 `wasLethal`, `attackerUuid`, `damagerEntityType`, `weaponBytes`, `projectileBytes`,
                 `distance`, `yaw`, `pitch`, `dealtOrder`, `answeringAttackerUuid`,
                 `answeringVictimUuid`, `lawfulness`, `attackerLife`, `victimSideLife`)
            VALUES (#{entity.uniqueIdentifier}, #{entity.investigationUuid}, #{entity.damageType}, #{entity.timestampEpochMs}, #{entity.victimUuid},
                    #{entity.world}, #{entity.attackXLocation}, #{entity.attackYLocation}, #{entity.attackZLocation}, #{entity.wasHit}, #{entity.damage},
                    #{entity.wasLethal}, #{entity.attackerUuid}, #{entity.damagerEntityType}, #{entity.weaponBytes}, #{entity.projectileBytes},
                    #{entity.distance}, #{entity.yaw}, #{entity.pitch}, #{entity.dealtOrder}, #{entity.answeringAttackerUuid},
                    #{entity.answeringVictimUuid}, #{entity.lawfulness}, #{entity.attackerLife},
                    #{entity.victimSideLife})
            ON DUPLICATE KEY UPDATE `uniqueIdentifier` = `uniqueIdentifier`
            """)
    void insertIfAbsent(@Param("entity") @NotNull AttackEntity entity);

    @Override
    @Select("<script>SELECT " + COLUMNS + """
             FROM `Attack` a
            JOIN `Investigation` i ON i.`investigationUniqueIdentifier` = a.`investigationUuid`
            """ + LiveCases.IN_SCOPE + """
            ORDER BY a.`investigationUuid`, a.`dealtOrder`, a.`uniqueIdentifier`
            </script>""")
    @ConstructorArgs({
            @Arg(column = "uniqueIdentifier", javaType = UUID.class),
            @Arg(column = "investigationUuid", javaType = UUID.class),
            @Arg(column = "damageType", javaType = String.class),
            @Arg(column = "timestampEpochMs", javaType = long.class),
            @Arg(column = "victimUuid", javaType = UUID.class),
            @Arg(column = "world", javaType = UUID.class),
            @Arg(column = "attackXLocation", javaType = double.class),
            @Arg(column = "attackYLocation", javaType = double.class),
            @Arg(column = "attackZLocation", javaType = double.class),
            @Arg(column = "wasHit", javaType = boolean.class),
            @Arg(column = "damage", javaType = double.class),
            @Arg(column = "wasLethal", javaType = boolean.class),
            @Arg(column = "attackerUuid", javaType = UUID.class),
            @Arg(column = "damagerEntityType", javaType = String.class),
            @Arg(column = "weaponBytes", javaType = byte[].class),
            @Arg(column = "projectileBytes", javaType = byte[].class),
            @Arg(column = "distance", javaType = Double.class),
            @Arg(column = "yaw", javaType = Double.class),
            @Arg(column = "pitch", javaType = Double.class),
            @Arg(column = "dealtOrder", javaType = Integer.class),
            @Arg(column = "answeringAttackerUuid", javaType = UUID.class),
            @Arg(column = "answeringVictimUuid", javaType = UUID.class),
            @Arg(column = "lawfulness", javaType = String.class),
            @Arg(column = "attackerLife", javaType = Integer.class),
            @Arg(column = "victimSideLife", javaType = Integer.class)
    })
    @NotNull List<AttackEntity> selectIn(@Param("scope") @NotNull CaseScope scope);

    @Override
    @Select("SELECT " + COLUMNS + " FROM `Attack` a WHERE a.`uniqueIdentifier` = #{id}")
    @ConstructorArgs({
            @Arg(column = "uniqueIdentifier", javaType = UUID.class),
            @Arg(column = "investigationUuid", javaType = UUID.class),
            @Arg(column = "damageType", javaType = String.class),
            @Arg(column = "timestampEpochMs", javaType = long.class),
            @Arg(column = "victimUuid", javaType = UUID.class),
            @Arg(column = "world", javaType = UUID.class),
            @Arg(column = "attackXLocation", javaType = double.class),
            @Arg(column = "attackYLocation", javaType = double.class),
            @Arg(column = "attackZLocation", javaType = double.class),
            @Arg(column = "wasHit", javaType = boolean.class),
            @Arg(column = "damage", javaType = double.class),
            @Arg(column = "wasLethal", javaType = boolean.class),
            @Arg(column = "attackerUuid", javaType = UUID.class),
            @Arg(column = "damagerEntityType", javaType = String.class),
            @Arg(column = "weaponBytes", javaType = byte[].class),
            @Arg(column = "projectileBytes", javaType = byte[].class),
            @Arg(column = "distance", javaType = Double.class),
            @Arg(column = "yaw", javaType = Double.class),
            @Arg(column = "pitch", javaType = Double.class),
            @Arg(column = "dealtOrder", javaType = Integer.class),
            @Arg(column = "answeringAttackerUuid", javaType = UUID.class),
            @Arg(column = "answeringVictimUuid", javaType = UUID.class),
            @Arg(column = "lawfulness", javaType = String.class),
            @Arg(column = "attackerLife", javaType = Integer.class),
            @Arg(column = "victimSideLife", javaType = Integer.class)
    })
    @NotNull Optional<AttackEntity> selectById(@Param("id") @NotNull UUID id);
}
