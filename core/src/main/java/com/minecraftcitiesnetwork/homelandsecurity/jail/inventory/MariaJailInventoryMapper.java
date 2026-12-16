package com.minecraftcitiesnetwork.homelandsecurity.jail.inventory;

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
 * {@link JailInventoryMapper} for MariaDB and MySQL.
 */
public interface MariaJailInventoryMapper extends JailInventoryMapper {

    @Override
    @Select("""
            SELECT jailChangeUuid, playerUniqueIdentifier, status, storageBytes, armorBytes,
                   offHandBytes, confiscatedAtEpochMs, releasedAtEpochMs
            FROM JailInventory
            WHERE playerUniqueIdentifier = #{player}
            """)
    @ConstructorArgs({
            @Arg(column = "jailChangeUuid", javaType = UUID.class),
            @Arg(column = "playerUniqueIdentifier", javaType = UUID.class),
            @Arg(column = "status", javaType = String.class),
            @Arg(column = "storageBytes", javaType = byte[].class),
            @Arg(column = "armorBytes", javaType = byte[].class),
            @Arg(column = "offHandBytes", javaType = byte[].class),
            @Arg(column = "confiscatedAtEpochMs", javaType = Long.class),
            @Arg(column = "releasedAtEpochMs", javaType = Long.class)
    })
    @NotNull Optional<JailInventoryEntity> select(@Param("player") @NotNull UUID player);

    @Override
    @Insert("""
            INSERT INTO JailInventory (jailChangeUuid, playerUniqueIdentifier, status,
                                        storageBytes, armorBytes, offHandBytes,
                                        confiscatedAtEpochMs, releasedAtEpochMs)
            VALUES (#{entity.jailChangeUuid}, #{entity.playerUniqueIdentifier}, #{entity.status}, #{entity.storageBytes},
                    #{entity.armorBytes}, #{entity.offHandBytes}, #{entity.confiscatedAtEpochMs}, #{entity.releasedAtEpochMs})
            ON DUPLICATE KEY UPDATE
                jailChangeUuid = VALUES(jailChangeUuid),
                status = VALUES(status),
                storageBytes = VALUES(storageBytes),
                armorBytes = VALUES(armorBytes),
                offHandBytes = VALUES(offHandBytes),
                confiscatedAtEpochMs = VALUES(confiscatedAtEpochMs),
                releasedAtEpochMs = VALUES(releasedAtEpochMs)
            """)
    void upsert(@Param("entity") @NotNull JailInventoryEntity entity);

    @Override
    @Delete("""
            DELETE
            FROM JailInventory
            WHERE playerUniqueIdentifier = #{player}
            """)
    int delete(@Param("player") @NotNull UUID player);
}
