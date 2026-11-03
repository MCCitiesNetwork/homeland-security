package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.clue;

import com.destroystokyo.paper.profile.PlayerProfile;
import io.papermc.paper.registry.data.dialog.body.ItemDialogBody;
import net.democracycraft.democracyLib.api.data.SkinDto;
import net.democracycraft.democracyLib.api.dialog.DialogBody;
import net.democracycraft.homelandSecurity.api.gameplay.corpse.Corpse;
import net.democracycraft.homelandSecurity.api.gameplay.corpse.PlayerCorpse;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.clue.CorpseClueMenuConfig;
import net.democracycraft.homelandSecurity.internal.util.npc.Skins;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;

public abstract class CorpseClueMenu<CorpseType extends Corpse<?>, CorpseClueMenuConfigType extends CorpseClueMenuConfig> extends OwnedClueMenu<CorpseType, CorpseClueMenuConfigType> {

    protected final MurderInvestigation investigation;

    protected CorpseClueMenu(CorpseType clue, CorpseClueMenuConfigType config, MurderInvestigation investigation) {
        super(clue, config);
        this.investigation = investigation;
    }


    @DialogBody(id = "corpse_head_display", order = 2)
    public ItemDialogBody getCorpseHeadDisplay() {
        ItemStack head = new ItemStack(Material.PLAYER_HEAD);
        // The skin the player died in, from the corpse's own record - never from the body, which
        // only exists while the scene is active.
        SkinDto corpseSkin = clue instanceof PlayerCorpse playerCorpse ? playerCorpse.toDto().skin() : null;

        if(corpseSkin == null) {
            return null;
        }

        head.editMeta(meta -> {
            if(meta instanceof SkullMeta skullMeta) {
                PlayerProfile ownerProfile = Bukkit.createProfile(clue.getClueOwnerUniqueIdentifier());

                ownerProfile.setProperty(Skins.toProfileProperty(corpseSkin));

                skullMeta.setPlayerProfile(ownerProfile);
            }
        });

        return io.papermc.paper.registry.data.dialog.body.DialogBody
                .item(head)
                .height(config.getCorpseHeadDisplayHeight())
                .width(config.getCorpseHeadDisplayWidth())
                .build();
    }
}
