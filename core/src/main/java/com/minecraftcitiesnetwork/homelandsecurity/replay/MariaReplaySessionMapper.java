package com.minecraftcitiesnetwork.homelandsecurity.replay;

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
 * {@link ReplaySessionMapper} for MariaDB and MySQL.
 */
public interface MariaReplaySessionMapper extends ReplaySessionMapper {

    @Override
    @Insert("""
            INSERT INTO `ReplaySession`
                (`viewerUniqueIdentifier`, `investigationUniqueIdentifier`, `worldUniqueIdentifier`,
                 `x`, `y`, `z`, `yaw`, `pitch`, `originalGamemode`, `startedAtEpochMs`)
            VALUES (#{entity.viewerUniqueIdentifier}, #{entity.investigationUniqueIdentifier}, #{entity.worldUniqueIdentifier},
                    #{entity.x}, #{entity.y}, #{entity.z}, #{entity.yaw}, #{entity.pitch}, #{entity.originalGamemode}, #{entity.startedAtEpochMs})
            ON DUPLICATE KEY UPDATE
                `investigationUniqueIdentifier` = VALUES(`investigationUniqueIdentifier`),
                `worldUniqueIdentifier` = VALUES(`worldUniqueIdentifier`),
                `x` = VALUES(`x`),
                `y` = VALUES(`y`),
                `z` = VALUES(`z`),
                `yaw` = VALUES(`yaw`),
                `pitch` = VALUES(`pitch`),
                `originalGamemode` = VALUES(`originalGamemode`),
                `startedAtEpochMs` = VALUES(`startedAtEpochMs`)
            """)
    void upsert(@Param("entity") @NotNull ReplaySessionEntity entity);

    @Override
    @Select("""
            SELECT `viewerUniqueIdentifier`, `investigationUniqueIdentifier`, `worldUniqueIdentifier`,
                   `x`, `y`, `z`, `yaw`, `pitch`, `originalGamemode`, `startedAtEpochMs`
            FROM `ReplaySession`
            WHERE `viewerUniqueIdentifier` = #{viewer}
            """)
    @ConstructorArgs({
            @Arg(column = "viewerUniqueIdentifier", javaType = UUID.class),
            @Arg(column = "investigationUniqueIdentifier", javaType = UUID.class),
            @Arg(column = "worldUniqueIdentifier", javaType = UUID.class),
            @Arg(column = "x", javaType = double.class),
            @Arg(column = "y", javaType = double.class),
            @Arg(column = "z", javaType = double.class),
            @Arg(column = "yaw", javaType = double.class),
            @Arg(column = "pitch", javaType = double.class),
            @Arg(column = "originalGamemode", javaType = String.class),
            @Arg(column = "startedAtEpochMs", javaType = long.class)
    })
    @NotNull Optional<ReplaySessionEntity> selectByViewer(@Param("viewer") @NotNull UUID viewer);

    @Override
    @Delete("""
            DELETE
            FROM `ReplaySession`
            WHERE `viewerUniqueIdentifier` = #{viewer}
            """)
    void deleteByViewer(@Param("viewer") @NotNull UUID viewer);
}
