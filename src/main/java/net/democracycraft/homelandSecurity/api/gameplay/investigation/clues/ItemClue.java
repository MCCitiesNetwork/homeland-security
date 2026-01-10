package net.democracycraft.homelandSecurity.api.gameplay.investigation.clues;

import net.democracycraft.homelandSecurity.api.data.investigation.clues.ItemClueDto;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.clues.ItemClueImp;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.UUID;

public interface ItemClue extends OwnedClue<ItemClueDto> {


    ItemStack getItem();

    @NotNull ItemDisplay getItemDisplay(@NotNull Location location);

    // factory methods ------

    @Contract("_,_,_,_,_,_ -> new")
    private static @NotNull ItemClue getItemClue(@NotNull UUID clueOwnerUniqueIdentifier,
                                                 @NotNull Location location,
                                                 @NotNull String name,
                                                 @NotNull String description,
                                                 byte @NotNull [] bytes,
                                                 @NotNull UUID investigationUniqueIdentifier) {
        ItemClue itemClue = new ItemClueImp(
                clueOwnerUniqueIdentifier,
                Component.text(name),
                Component.text(description),
                bytes,
                location,
                investigationUniqueIdentifier
        );

        ItemMeta meta = itemClue.getItem().getItemMeta();
        if (meta != null) {
            meta.customName(itemClue.getKeyedDescribable().describable().name());
            List<Component> lore = meta.lore();
            if (lore != null) {
                lore.add(itemClue.getKeyedDescribable().describable().description());
            }

        }
        return itemClue;
    }

    @Contract("_,_,_,_ -> new")
    static @NotNull ItemClue weaponOfVictim(@NotNull UUID victimUniqueIdentifier,
                                            @NotNull Location location,
                                            byte @NotNull [] bytes,
                                            @NotNull UUID investigationUniqueIdentifier) {
        NamespacedKey key = new NamespacedKey(HomelandSecurity.getInstance(), "clue.weapon.victim");
        return getItemClue(victimUniqueIdentifier, location, Text.WEAPON_VICTIM_NAME, Text.WEAPON_VICTIM_DESCRIPTION, bytes, investigationUniqueIdentifier);
    }


    @Contract("_,_,_,_ -> new")
    static @NotNull ItemClue weaponOfAttacker(@NotNull UUID attackerUniqueIdentifier,
                                              @NotNull Location location,
                                              byte @NotNull [] bytes,
                                              @NotNull UUID investigationUniqueIdentifier) {
        NamespacedKey key = new NamespacedKey(HomelandSecurity.getInstance(), "clue.weapon.attacker");

        return getItemClue(
                attackerUniqueIdentifier,
                location,
                Text.WEAPON_ATTACKER_NAME,
                Text.WEAPON_ATTACKER_DESCRIPTION,
                bytes,
                investigationUniqueIdentifier
        );
    }

    @Contract("_,_,_,_ -> new")
    static @NotNull ItemClue projectile(@NotNull UUID shooterUniqueIdentifier,
                                        @NotNull Location location,
                                        byte @NotNull [] bytes,
                                        @NotNull UUID investigationUniqueIdentifier) {
        NamespacedKey key = new NamespacedKey(HomelandSecurity.getInstance(), "clue.projectile");
        return getItemClue(
                shooterUniqueIdentifier,
                location,
                Text.PROJECTILE_NAME,
                Text.PROJECTILE_DESCRIPTION,
                bytes,
                investigationUniqueIdentifier
        );
    }

      final class Text {
        public static final String WEAPON_VICTIM_NAME = "Victim's weapon";
        public static final String WEAPON_VICTIM_DESCRIPTION = "A weapon found at the crime scene, believed to belong to the victim.";

        public static final String WEAPON_ATTACKER_NAME = "Attacker's weapon";
        public static final String WEAPON_ATTACKER_DESCRIPTION = "A weapon used during the attack.";

        public static final String PROJECTILE_NAME = "Projectile evidence";
        public static final String PROJECTILE_DESCRIPTION = "A projectile recovered near the impact location.";

        private Text() {}
    }

}
