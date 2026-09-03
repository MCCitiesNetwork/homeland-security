package net.democracycraft.homelandSecurity.api.gameplay.investigation.clues;

import net.democracycraft.homelandSecurity.api.data.investigation.clues.ItemClueDto;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.clues.ItemClueImp;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public interface ItemClue extends OwnedClue<ItemClueDto> {


    @NotNull ItemStack getItem();

    // factory methods ------

    @Contract("_,_,_,_,_,_ -> new")
    private static @NotNull ItemClue getItemClue(
            @NotNull UUID clueOwnerUniqueIdentifier,
            @NotNull Location location,
            @NotNull String name,
            @NotNull String description,
            byte @NotNull [] bytes,
            @NotNull UUID investigationUniqueIdentifier
    ) {
        final Component clueName = Component.text(name);
        final Component clueDescription = Component.text(description);

        // The name and the extra lore line have to be written before the clue is built:
        // ItemClue#getItem hands back a clone, so editing the meta of the finished clue would
        // update a copy and leave the stored item untouched.
        final ItemStack item = ItemStack.deserializeBytes(bytes);
        item.editMeta(meta -> {
            meta.customName(clueName);
            final List<Component> existingLore = meta.lore();
            final List<Component> lore = existingLore == null ? new ArrayList<>() : new ArrayList<>(existingLore);
            lore.add(clueDescription);
            meta.lore(lore);
        });

        return new ItemClueImp(
                clueOwnerUniqueIdentifier,
                clueName,
                clueDescription,
                item.serializeAsBytes(),
                location,
                investigationUniqueIdentifier
        );
    }

    @Contract("_,_,_,_ -> new")
    static @NotNull ItemClue weaponOfVictim(
            @NotNull UUID victimUniqueIdentifier,
            @NotNull Location location,
            byte @NotNull [] bytes,
            @NotNull UUID investigationUniqueIdentifier
    ) {
        return getItemClue(victimUniqueIdentifier, location, Text.WEAPON_VICTIM_NAME, Text.WEAPON_VICTIM_DESCRIPTION, bytes, investigationUniqueIdentifier);
    }


    @Contract("_,_,_,_ -> new")
    static @NotNull ItemClue weaponOfAttacker(@NotNull UUID attackerUniqueIdentifier,
                                              @NotNull Location location,
                                              byte @NotNull [] bytes,
                                              @NotNull UUID investigationUniqueIdentifier) {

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
