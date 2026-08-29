package net.democracycraft.homelandSecurity.api.data.damage;

import net.democracycraft.homelandSecurity.api.data.LocationDto;
import net.democracycraft.homelandSecurity.api.data.TimestampDto;
import net.democracycraft.homelandSecurity.internal.data.damage.WeaponAttackDtoImp;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

public interface WeaponAttackDto extends AttackerAttackDto {

    byte @NotNull [] getWeaponBytes();

    @Contract(" -> new")
    default @NotNull ItemStack getItemStack(){
        byte[] weaponBytes = getWeaponBytes();

        if (weaponBytes.length == 0) {
            return new ItemStack(Material.AIR);
        }

        try {
            return ItemStack.deserializeBytes(weaponBytes);
        } catch (IllegalArgumentException | IllegalStateException ex) {
            return new ItemStack(Material.AIR);
        }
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
        return new WeaponAttackDtoImp(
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
        return new WeaponAttackDtoImp(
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
