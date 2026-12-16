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
import org.jetbrains.annotations.NotNull;

/**
 * {@link ItemClueMapper} for MariaDB and MySQL.
 */
public interface MariaItemClueMapper extends ItemClueMapper {

    @Override
    @Insert("""
            INSERT INTO `ItemClue`
                (`keyName`, `namespace`, `name`, `description`, `investigationUuid`, `clueUniqueIdentifier`,
                 `clueType`, `worldUniqueIdentifier`, `clueXLocation`, `clueYLocation`, `clueZLocation`,
                 `clueYaw`, `cluePitch`, `ownerUuid`, `itemBytes`)
            VALUES (#{entity.keyName}, #{entity.namespace}, #{entity.name}, #{entity.description}, #{entity.investigationUuid}, #{entity.clueUniqueIdentifier},
                    #{entity.clueType}, #{entity.worldUniqueIdentifier}, #{entity.clueXLocation}, #{entity.clueYLocation}, #{entity.clueZLocation},
                    #{entity.clueYaw}, #{entity.cluePitch}, #{entity.ownerUuid}, #{entity.itemBytes})
            ON DUPLICATE KEY UPDATE `clueUniqueIdentifier` = `clueUniqueIdentifier`
            """)
    void insertIfAbsent(@Param("entity") @NotNull ItemClueEntity entity);

    @NotNull String COLUMNS = """
            c.`keyName`, c.`namespace`, c.`name`, c.`description`, c.`investigationUuid`,
            c.`clueUniqueIdentifier`, c.`clueType`, c.`worldUniqueIdentifier`, c.`clueXLocation`,
            c.`clueYLocation`, c.`clueZLocation`, c.`clueYaw`, c.`cluePitch`, c.`ownerUuid`,
            c.`itemBytes`
            """;

    @Override
    @Select("<script>SELECT " + COLUMNS + """
             FROM `ItemClue` c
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
            @Arg(column = "ownerUuid", javaType = UUID.class),
            @Arg(column = "itemBytes", javaType = byte[].class)
    })
    @NotNull List<ItemClueEntity> selectIn(@Param("scope") @NotNull CaseScope scope);
}
