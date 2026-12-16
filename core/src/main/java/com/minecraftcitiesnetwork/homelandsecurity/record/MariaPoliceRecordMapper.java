package com.minecraftcitiesnetwork.homelandsecurity.record;

import java.util.Optional;
import java.util.UUID;
import org.apache.ibatis.annotations.Arg;
import org.apache.ibatis.annotations.ConstructorArgs;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.jetbrains.annotations.NotNull;

/**
 * {@link PoliceRecordMapper} for MariaDB and MySQL.
 */
public interface MariaPoliceRecordMapper extends PoliceRecordMapper {

    @Override
    @Insert("""
            INSERT INTO `PoliceRecord` (`playerUniqueIdentifier`, `createdAtEpochMs`)
            VALUES (#{entity.playerUniqueIdentifier}, #{entity.createdAtEpochMs})
            ON DUPLICATE KEY UPDATE `createdAtEpochMs` = VALUES(`createdAtEpochMs`)
            """)
    void upsert(@Param("entity") @NotNull PoliceRecordEntity entity);

    @Override
    @Select("""
            SELECT `playerUniqueIdentifier`, `createdAtEpochMs`
            FROM `PoliceRecord`
            WHERE `playerUniqueIdentifier` = #{player}
            """)
    @ConstructorArgs({
            @Arg(column = "playerUniqueIdentifier", javaType = UUID.class),
            @Arg(column = "createdAtEpochMs", javaType = long.class)
    })
    @NotNull Optional<PoliceRecordEntity> select(@Param("player") @NotNull UUID player);
}
