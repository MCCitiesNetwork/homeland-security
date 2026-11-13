package net.democracycraft.homelandSecurity.internal.util.database.mapper;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * Reads and writes {@code jail_inventory}.
 */
public interface JailInventoryMapper {

    @Select("""
            SELECT jail_change_uuid, player_unique_identifier, status, storage_bytes, armor_bytes,
                   off_hand_bytes, confiscated_at_epoch_ms, released_at_epoch_ms
            FROM jail_inventory
            WHERE player_unique_identifier = #{player}
            """)
    @Nullable JailInventoryRow select(@Param("player") @NotNull UUID player);

    /** Writes the whole row. A row already stored for the prisoner has every column replaced. */
    @Insert("""
            INSERT INTO jail_inventory (jail_change_uuid, player_unique_identifier, status,
                                        storage_bytes, armor_bytes, off_hand_bytes,
                                        confiscated_at_epoch_ms, released_at_epoch_ms)
            VALUES (#{jailChangeUuid}, #{playerUniqueIdentifier}, #{status}, #{storageBytes},
                    #{armorBytes}, #{offHandBytes}, #{confiscatedAtEpochMs}, #{releasedAtEpochMs})
            ON DUPLICATE KEY UPDATE
                jail_change_uuid = VALUES(jail_change_uuid),
                status = VALUES(status),
                storage_bytes = VALUES(storage_bytes),
                armor_bytes = VALUES(armor_bytes),
                off_hand_bytes = VALUES(off_hand_bytes),
                confiscated_at_epoch_ms = VALUES(confiscated_at_epoch_ms),
                released_at_epoch_ms = VALUES(released_at_epoch_ms)
            """)
    void upsert(@NotNull JailInventoryRow row);

    /** @return how many rows went, which is what claims the belongings: one, or none */
    @Delete("DELETE FROM jail_inventory WHERE player_unique_identifier = #{player}")
    int delete(@Param("player") @NotNull UUID player);
}
