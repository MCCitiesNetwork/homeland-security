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
 * {@link PlayerKillPairMapper} for MariaDB and MySQL.
 */
public interface MariaPlayerKillPairMapper extends PlayerKillPairMapper {

    @Override
    @Select("""
            SELECT pairUuid, killerUniqueIdentifier, victimUniqueIdentifier, killCount,
                   lastDecayAtEpochMs
            FROM PlayerKillPair
            """)
    @ConstructorArgs({
            @Arg(column = "pairUuid", javaType = UUID.class),
            @Arg(column = "killerUniqueIdentifier", javaType = UUID.class),
            @Arg(column = "victimUniqueIdentifier", javaType = UUID.class),
            @Arg(column = "killCount", javaType = int.class),
            @Arg(column = "lastDecayAtEpochMs", javaType = long.class)
    })
    @NotNull List<PlayerKillPairEntity> selectAll();

    @Override
    @Insert("""
            INSERT INTO PlayerKillPair (pairUuid, killerUniqueIdentifier, victimUniqueIdentifier,
                                           killCount, lastDecayAtEpochMs)
            VALUES (#{entity.pairUuid}, #{entity.killerUniqueIdentifier}, #{entity.victimUniqueIdentifier}, #{entity.killCount},
                    #{entity.lastDecayAtEpochMs})
            ON DUPLICATE KEY UPDATE
                killerUniqueIdentifier = VALUES(killerUniqueIdentifier),
                victimUniqueIdentifier = VALUES(victimUniqueIdentifier),
                killCount = VALUES(killCount),
                lastDecayAtEpochMs = VALUES(lastDecayAtEpochMs)
            """)
    void upsert(@Param("entity") @NotNull PlayerKillPairEntity entity);

    @Override
    @Delete("""
            DELETE
            FROM PlayerKillPair
            WHERE pairUuid = #{pairUuid}
            """)
    int delete(@Param("pairUuid") @NotNull UUID pairUuid);
}
