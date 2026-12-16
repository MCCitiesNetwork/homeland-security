package com.minecraftcitiesnetwork.homelandsecurity.jail.escape;

import java.util.Optional;
import java.util.UUID;
import org.apache.ibatis.annotations.Arg;
import org.apache.ibatis.annotations.ConstructorArgs;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.jetbrains.annotations.NotNull;

/**
 * {@link FugitiveStatusMapper} for MariaDB and MySQL.
 */
public interface MariaFugitiveStatusMapper extends FugitiveStatusMapper {

    @Override
    @Select("""
            SELECT playerUniqueIdentifier, timeAsFugitive, isFugitive
            FROM FugitiveStatus
            WHERE playerUniqueIdentifier = #{player}
            """)
    @ConstructorArgs({
            @Arg(column = "playerUniqueIdentifier", javaType = UUID.class),
            @Arg(column = "timeAsFugitive", javaType = long.class),
            @Arg(column = "isFugitive", javaType = boolean.class)
    })
    @NotNull Optional<FugitiveStatusEntity> select(@Param("player") @NotNull UUID player);

    @Override
    @Insert("""
            INSERT INTO FugitiveStatus (playerUniqueIdentifier, timeAsFugitive, isFugitive)
            VALUES (#{entity.playerUniqueIdentifier}, #{entity.timeAsFugitive}, #{entity.isFugitive})
            ON DUPLICATE KEY UPDATE
                timeAsFugitive = VALUES(timeAsFugitive),
                isFugitive = VALUES(isFugitive)
            """)
    void upsert(@Param("entity") @NotNull FugitiveStatusEntity entity);
}
