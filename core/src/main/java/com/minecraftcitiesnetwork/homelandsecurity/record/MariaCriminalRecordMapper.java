package com.minecraftcitiesnetwork.homelandsecurity.record;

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
 * {@link CriminalRecordMapper} for MariaDB and MySQL.
 */
public interface MariaCriminalRecordMapper extends CriminalRecordMapper {

    @Override
    @Insert("""
            INSERT INTO `CriminalRecord` (`playerUniqueIdentifier`, `wantedLevel`, `createdAtEpochMs`)
            VALUES (#{entity.playerUniqueIdentifier}, #{entity.wantedLevel}, #{entity.createdAtEpochMs})
            ON DUPLICATE KEY UPDATE
                `wantedLevel` = VALUES(`wantedLevel`),
                `createdAtEpochMs` = VALUES(`createdAtEpochMs`)
            """)
    void upsert(@Param("entity") @NotNull CriminalRecordEntity entity);

    @Override
    @Select("""
            SELECT `playerUniqueIdentifier`, `wantedLevel`, `createdAtEpochMs`
            FROM `CriminalRecord`
            WHERE `playerUniqueIdentifier` = #{player}
            """)
    @ConstructorArgs({
            @Arg(column = "playerUniqueIdentifier", javaType = UUID.class),
            @Arg(column = "wantedLevel", javaType = int.class),
            @Arg(column = "createdAtEpochMs", javaType = long.class)
    })
    @NotNull Optional<CriminalRecordEntity> select(@Param("player") @NotNull UUID player);

    @Override
    @Select("""
            SELECT `playerUniqueIdentifier`, `wantedLevel`, `createdAtEpochMs`
            FROM `CriminalRecord`
            WHERE `wantedLevel` > 0
            """)
    @ConstructorArgs({
            @Arg(column = "playerUniqueIdentifier", javaType = UUID.class),
            @Arg(column = "wantedLevel", javaType = int.class),
            @Arg(column = "createdAtEpochMs", javaType = long.class)
    })
    @NotNull List<CriminalRecordEntity> selectWanted();
}
