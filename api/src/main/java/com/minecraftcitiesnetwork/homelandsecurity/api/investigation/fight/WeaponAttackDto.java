package com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight;

import com.minecraftcitiesnetwork.homelandsecurity.api.data.LocationDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.data.TimestampDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.util.StoredItems;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

public interface WeaponAttackDto extends AttackerAttackDto {

    byte @NotNull [] weaponBytes();

    @Contract(" -> new")
    default @NotNull ItemStack itemStack(){
        return StoredItems.read(weaponBytes());
    }

    @Contract("_, _, _, _, _, _, _, _ -> new")
    static @NotNull WeaponAttackDto of(
            @NotNull TimestampDto timestamp,
            @NotNull UUID attackerUniqueIdentifier,
            @NotNull UUID victimUniqueIdentifier,
            @NotNull LocationDto location,
            boolean wasHit,
            double damage,
            boolean wasLethal,
            byte @NotNull [] weaponBytes
    ) {
        return new RecordedWeaponAttack(
                timestamp,
                attackerUniqueIdentifier,
                victimUniqueIdentifier,
                location,
                wasHit,
                damage,
                wasLethal,
                weaponBytes
        );
    }

    @Contract("_,_, _, _, _, _, _, _, _ -> new")
    static @NotNull WeaponAttackDto of(
            @NotNull UUID attackUniqueIdentifier,
            @NotNull TimestampDto timestamp,
            @NotNull UUID attackerUniqueIdentifier,
            @NotNull UUID victimUniqueIdentifier,
            @NotNull LocationDto location,
            boolean wasHit,
            double damage,
            boolean wasLethal,
            byte @NotNull [] weaponBytes
    ) {
        return new RecordedWeaponAttack(
                attackUniqueIdentifier,
                timestamp,
                attackerUniqueIdentifier,
                victimUniqueIdentifier,
                location,
                wasHit,
                damage,
                wasLethal,
                weaponBytes
        );
    }

}
