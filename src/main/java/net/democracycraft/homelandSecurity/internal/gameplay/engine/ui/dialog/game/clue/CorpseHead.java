package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.clue;

import com.destroystokyo.paper.profile.PlayerProfile;
import com.destroystokyo.paper.profile.ProfileProperty;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.body.ItemDialogBody;
import net.democracycraft.homelandSecurity.api.gameplay.corpse.Corpse;
import net.democracycraft.homelandSecurity.api.gameplay.corpse.PlayerCorpse;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.clues.corpse.entity.PlayerCorpseImp;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** The head of a body, drawn on the screens that show one. */
public final class CorpseHead {

    private CorpseHead() {
    }

    /** The head of a body, in the skin they died in; null when the corpse has no recorded skin. */
    public static @Nullable ItemDialogBody of(@NotNull Corpse<?> clue, int height, int width) {
        ItemStack head = new ItemStack(Material.PLAYER_HEAD);
        // The skin the player died in, from the corpse's own record - never from the body, which
        // only exists while the scene is active.
        ProfileProperty corpseSkin = clue instanceof PlayerCorpse playerCorpse ? playerCorpse.toDto().skin() : null;

        if(corpseSkin == null) {
            // Recorded without one: asked for now, and shown from the next time this opens.
            if (clue instanceof PlayerCorpseImp playerCorpse) {
                playerCorpse.lookUpMissingSkin();
            }
            return null;
        }

        head.editMeta(meta -> {
            if(meta instanceof SkullMeta skullMeta) {
                PlayerProfile ownerProfile = Bukkit.createProfile(clue.getClueOwnerUniqueIdentifier());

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
