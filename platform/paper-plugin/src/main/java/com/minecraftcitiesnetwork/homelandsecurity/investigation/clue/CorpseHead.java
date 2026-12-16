package com.minecraftcitiesnetwork.homelandsecurity.investigation.clue;

import com.destroystokyo.paper.profile.PlayerProfile;
import com.destroystokyo.paper.profile.ProfileProperty;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.corpse.Corpse;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.corpse.PlayerCorpse;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.clue.corpse.PlayerCorpseImp;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.MenuDialogs;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;

/** The head of a body, drawn on the screens that show one. */
public final class CorpseHead {

    private CorpseHead() {
    }

    /** The head of a body, in the skin they died in; no line when the corpse has no recorded skin. */
    public static @NotNull DialogBody of(@NotNull Corpse<?> clue, int height, int width) {
        ItemStack head = new ItemStack(Material.PLAYER_HEAD);
        // The skin the player died in, from the corpse's own record - never from the body, which
        // only exists while the scene is active.
        Optional<ProfileProperty> recordedSkin = clue instanceof PlayerCorpse playerCorpse ? playerCorpse.toDto().skin() : Optional.empty();

        if(recordedSkin.isEmpty()) {
            // Recorded without one: asked for now, and shown from the next time this opens.
            if (clue instanceof PlayerCorpseImp playerCorpse) {
                playerCorpse.lookUpMissingSkin();
            }
            return MenuDialogs.noLine();
        }

        ProfileProperty corpseSkin = recordedSkin.orElseThrow();
        head.editMeta(meta -> {
            if(meta instanceof SkullMeta skullMeta) {
                PlayerProfile ownerProfile = Bukkit.createProfile(clue.clueOwnerUniqueIdentifier());

                ownerProfile.setProperty(corpseSkin);

                skullMeta.setPlayerProfile(ownerProfile);
            }
        });

        return DialogBody
                .item(head)
                .height(height)
                .width(width)
                .build();
    }
}
