package com.minecraftcitiesnetwork.homelandsecurity.investigation.clue;

import com.minecraftcitiesnetwork.homelandsecurity.investigation.CaseScope;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.LiveCases;

import java.util.List;
import java.util.UUID;
import org.apache.ibatis.annotations.Arg;
import org.apache.ibatis.annotations.ConstructorArgs;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * {@link CorpseClueMapper} for MariaDB and MySQL.
 */
public interface MariaCorpseClueMapper extends CorpseClueMapper {

    @NotNull String PLAYER_COLUMNS = """
            c.`keyName`, c.`namespace`, c.`name`, c.`description`, c.`investigationUuid`,
            c.`clueUniqueIdentifier`, c.`clueType`, c.`worldUniqueIdentifier`, c.`clueXLocation`,
            c.`clueYLocation`, c.`clueZLocation`, c.`clueYaw`, c.`cluePitch`,
            c.`ownerEntityUniqueIdentifier`, c.`timeOfDeathEpochMs`, c.`skinValue`, c.`skinSignature`
            """;

    @NotNull String TAMEABLE_COLUMNS = """
            c.`keyName`, c.`namespace`, c.`name`, c.`description`, c.`investigationUuid`,
            c.`clueUniqueIdentifier`, c.`clueType`, c.`worldUniqueIdentifier`, c.`clueXLocation`,
            c.`clueYLocation`, c.`clueZLocation`, c.`clueYaw`, c.`cluePitch`,
            c.`ownerEntityUniqueIdentifier`, c.`timeOfDeathEpochMs`, c.`entityUuid`, c.`entityType`,
            c.`tameableOwnerUuid`, c.`petSerializedComponentName`, c.`collarColor`
            """;

    @Override
    @Insert("""
            INSERT INTO `PlayerCorpseClue`
                (`keyName`, `namespace`, `name`, `description`, `investigationUuid`, `clueUniqueIdentifier`,
                 `clueType`, `worldUniqueIdentifier`, `clueXLocation`, `clueYLocation`, `clueZLocation`,
                 `clueYaw`, `cluePitch`, `ownerEntityUniqueIdentifier`, `timeOfDeathEpochMs`,
                 `skinValue`, `skinSignature`)
            VALUES (#{entity.keyName}, #{entity.namespace}, #{entity.name}, #{entity.description}, #{entity.investigationUuid}, #{entity.clueUniqueIdentifier},
                    #{entity.clueType}, #{entity.worldUniqueIdentifier}, #{entity.clueXLocation}, #{entity.clueYLocation}, #{entity.clueZLocation},
                    #{entity.clueYaw}, #{entity.cluePitch}, #{entity.ownerEntityUniqueIdentifier}, #{entity.timeOfDeathEpochMs},
                    #{entity.skinValue}, #{entity.skinSignature})
            ON DUPLICATE KEY UPDATE `clueUniqueIdentifier` = `clueUniqueIdentifier`
            """)
    void insertPlayerIfAbsent(@Param("entity") @NotNull PlayerCorpseClueEntity entity);

    @Override
    @Insert("""
            INSERT INTO `TameableCorpseClue`
                (`keyName`, `namespace`, `name`, `description`, `investigationUuid`, `clueUniqueIdentifier`,
                 `clueType`, `worldUniqueIdentifier`, `clueXLocation`, `clueYLocation`, `clueZLocation`,
                 `clueYaw`, `cluePitch`, `ownerEntityUniqueIdentifier`, `timeOfDeathEpochMs`,
                 `entityUuid`, `entityType`, `tameableOwnerUuid`, `petSerializedComponentName`, `collarColor`)
            VALUES (#{entity.keyName}, #{entity.namespace}, #{entity.name}, #{entity.description}, #{entity.investigationUuid}, #{entity.clueUniqueIdentifier},
                    #{entity.clueType}, #{entity.worldUniqueIdentifier}, #{entity.clueXLocation}, #{entity.clueYLocation}, #{entity.clueZLocation},
                    #{entity.clueYaw}, #{entity.cluePitch}, #{entity.ownerEntityUniqueIdentifier}, #{entity.timeOfDeathEpochMs},
                    #{entity.entityUuid}, #{entity.entityType}, #{entity.tameableOwnerUuid}, #{entity.petSerializedComponentName}, #{entity.collarColor})
            ON DUPLICATE KEY UPDATE `clueUniqueIdentifier` = `clueUniqueIdentifier`
            """)
    void insertTameableIfAbsent(@Param("entity") @NotNull TameableCorpseClueEntity entity);

    @Override
    @Select("<script>SELECT " + PLAYER_COLUMNS + """
             FROM `PlayerCorpseClue` c
            JOIN `Investigation` i ON i.`investigationUniqueIdentifier` = c.`investigationUuid`
            """ + LiveCases.IN_SCOPE + """
            ORDER BY c.`investigationUuid`, c.`clueUniqueIdentifier`
            </script>""")
    @ConstructorArgs({
            @Arg(column = "keyName", javaType = String.class),
            @Arg(column = "namespace", javaType = String.class),
            @Arg(column = "name", javaType = String.class),
            @Arg(column = "description", javaType = String.class),
            @Arg(column = "investigationUuid", javaType = UUID.class),
            @Arg(column = "clueUniqueIdentifier", javaType = UUID.class),
            @Arg(column = "clueType", javaType = String.class),
            @Arg(column = "worldUniqueIdentifier", javaType = UUID.class),
            @Arg(column = "clueXLocation", javaType = double.class),
            @Arg(column = "clueYLocation", javaType = double.class),
            @Arg(column = "clueZLocation", javaType = double.class),
            @Arg(column = "clueYaw", javaType = float.class),
            @Arg(column = "cluePitch", javaType = float.class),
            @Arg(column = "ownerEntityUniqueIdentifier", javaType = UUID.class),
            @Arg(column = "timeOfDeathEpochMs", javaType = long.class),
            @Arg(column = "skinValue", javaType = String.class),
            @Arg(column = "skinSignature", javaType = String.class)
    })
    @NotNull List<PlayerCorpseClueEntity> selectPlayerCorpsesIn(@Param("scope") @NotNull CaseScope scope);

    @Override
    @Select("<script>SELECT " + TAMEABLE_COLUMNS + """
             FROM `TameableCorpseClue` c
            JOIN `Investigation` i ON i.`investigationUniqueIdentifier` = c.`investigationUuid`
            """ + LiveCases.IN_SCOPE + """
            ORDER BY c.`investigationUuid`, c.`clueUniqueIdentifier`
            </script>""")
    @ConstructorArgs({
            @Arg(column = "keyName", javaType = String.class),
            @Arg(column = "namespace", javaType = String.class),
            @Arg(column = "name", javaType = String.class),
            @Arg(column = "description", javaType = String.class),
            @Arg(column = "investigationUuid", javaType = UUID.class),
            @Arg(column = "clueUniqueIdentifier", javaType = UUID.class),
            @Arg(column = "clueType", javaType = String.class),
            @Arg(column = "worldUniqueIdentifier", javaType = UUID.class),
            @Arg(column = "clueXLocation", javaType = double.class),
            @Arg(column = "clueYLocation", javaType = double.class),
            @Arg(column = "clueZLocation", javaType = double.class),
            @Arg(column = "clueYaw", javaType = float.class),
            @Arg(column = "cluePitch", javaType = float.class),
            @Arg(column = "ownerEntityUniqueIdentifier", javaType = UUID.class),
            @Arg(column = "timeOfDeathEpochMs", javaType = long.class),
            @Arg(column = "entityUuid", javaType = UUID.class),
            @Arg(column = "entityType", javaType = String.class),
            @Arg(column = "tameableOwnerUuid", javaType = UUID.class),
            @Arg(column = "petSerializedComponentName", javaType = String.class),
            @Arg(column = "collarColor", javaType = String.class)
    })
    @NotNull List<TameableCorpseClueEntity> selectTameableCorpsesIn(@Param("scope") @NotNull CaseScope scope);

    @Override
    @Update("""
            UPDATE `PlayerCorpseClue`
            SET `skinValue` = #{value}, `skinSignature` = #{signature}
            WHERE `clueUniqueIdentifier` = #{corpse}
            """)
    void updatePlayerSkin(@Param("corpse") @NotNull UUID corpse,
                          @Param("value") @NotNull String value,
                          @Param("signature") @Nullable String signature);
}
