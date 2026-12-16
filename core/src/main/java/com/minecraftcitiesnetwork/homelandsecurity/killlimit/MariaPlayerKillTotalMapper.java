package com.minecraftcitiesnetwork.homelandsecurity.killlimit;

import java.util.List;
import java.util.UUID;
import org.apache.ibatis.annotations.Arg;
import org.apache.ibatis.annotations.ConstructorArgs;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.jetbrains.annotations.NotNull;

/**
 * {@link PlayerKillTotalMapper} for MariaDB and MySQL.
 */
public interface MariaPlayerKillTotalMapper extends PlayerKillTotalMapper {

    @Override
    @Select("""
            SELECT killerUniqueIdentifier, killCount, lastDecayAtEpochMs
            FROM PlayerKillTotal
            """)
    @ConstructorArgs({
            @Arg(column = "killerUniqueIdentifier", javaType = UUID.class),
            @Arg(column = "killCount", javaType = int.class),
            @Arg(column = "lastDecayAtEpochMs", javaType = long.class)
    })
    @NotNull List<PlayerKillTotalEntity> selectAll();

    @Override
    @Insert("""
            INSERT INTO PlayerKillTotal (killerUniqueIdentifier, killCount, lastDecayAtEpochMs)
            VALUES (#{entity.killerUniqueIdentifier}, #{entity.killCount}, #{entity.lastDecayAtEpochMs})
            ON DUPLICATE KEY UPDATE
                killCount = VALUES(killCount),
                lastDecayAtEpochMs = VALUES(lastDecayAtEpochMs)
            """)
    void upsert(@Param("entity") @NotNull PlayerKillTotalEntity entity);

    @Override
    @Delete("""
            DELETE
            FROM PlayerKillTotal
            WHERE killerUniqueIdentifier = #{killer}
            """)
    int delete(@Param("killer") @NotNull UUID killer);
}
