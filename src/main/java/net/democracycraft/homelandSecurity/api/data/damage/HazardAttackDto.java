package net.democracycraft.homelandSecurity.api.data.damage;

import net.democracycraft.homelandSecurity.api.data.LocationDto;
import net.democracycraft.homelandSecurity.api.data.TimestampDto;
import net.democracycraft.homelandSecurity.internal.data.damage.HazardAttackDtoImp;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * Damage the world dealt to somebody a player had just put in its way: the landing after a fishing
 * rod launched them, the lava they were knocked into.
 * <p>
 * The attacker is whoever put them there, which is why this is an {@link AttackerAttackDto}: blame,
 * the killing blow and self-defence all read it as that player's hit.
 * <p>
 * Deliberately not a {@link WeaponAttackDto}, though it carries an item. The item is what the
 * attacker launched or struck them with, not what hurt them, and the attacker was not standing
 * beside them when it happened. Read as a weapon attack, a fall would be reported as a melee
 * killing, replayed with the attacker swinging at the landing spot, and laid at the scene as a
 * melee weapon.
 */
public interface HazardAttackDto extends AttackerAttackDto {

    /** What hurt them. */
    @NotNull Hazard getHazard();

    /** The item the attacker put them there with, as an attack stores a weapon. Empty for bare hands. */
    byte @NotNull [] getCauseBytes();

    /** The item the attacker put them there with; air for bare hands or bytes that cannot be read. */
    @Contract(" -> new")
    default @NotNull ItemStack getCauseItemStack() {
        byte[] causeBytes = getCauseBytes();
        if (causeBytes.length == 0) {
            return new ItemStack(Material.AIR);
        }
        try {
            return ItemStack.deserializeBytes(causeBytes);
        } catch (IllegalArgumentException | IllegalStateException ex) {
            return new ItemStack(Material.AIR);
        }
    }

    @Contract("_, _, _, _, _, _, _, _ -> new")
    static @NotNull HazardAttackDto of(
            @NotNull TimestampDto timestamp,
            @NotNull UUID attackerUniqueIdentifier,
            @NotNull UUID victimUniqueIdentifier,
            @NotNull LocationDto location,
            double damage,
            boolean wasLethal,
            @NotNull Hazard hazard,
            byte @NotNull [] causeBytes
    ) {
        return new HazardAttackDtoImp(
                timestamp,
                attackerUniqueIdentifier,
                victimUniqueIdentifier,
                location,
                damage,
                wasLethal,
                hazard,
                causeBytes
        );
    }

    @Contract("_, _, _, _, _, _, _, _, _ -> new")
    static @NotNull HazardAttackDto of(
            @NotNull UUID attackUniqueIdentifier,
            @NotNull TimestampDto timestamp,
            @NotNull UUID attackerUniqueIdentifier,
            @NotNull UUID victimUniqueIdentifier,
            @NotNull LocationDto location,
            double damage,
            boolean wasLethal,
            @NotNull Hazard hazard,
            byte @NotNull [] causeBytes
    ) {
        return new HazardAttackDtoImp(
                attackUniqueIdentifier,
                timestamp,
                attackerUniqueIdentifier,
                victimUniqueIdentifier,
                location,
                damage,
                wasLethal,
                hazard,
                causeBytes
        );
    }
}
