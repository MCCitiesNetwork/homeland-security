package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.clue;

import com.destroystokyo.paper.profile.PlayerProfile;
import com.destroystokyo.paper.profile.ProfileProperty;
import io.papermc.paper.registry.data.dialog.body.ItemDialogBody;
import net.democracycraft.democracyLib.api.data.SkinDto;
import net.democracycraft.democracyLib.api.dialog.DialogBody;
import net.democracycraft.homelandSecurity.api.gameplay.corpse.Corpse;
import net.democracycraft.homelandSecurity.api.gameplay.corpse.PlayerCorpse;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
import net.democracycraft.homelandSecurity.api.util.npc.NPC;
import net.democracycraft.homelandSecurity.api.util.npc.PacketNPC;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.clue.CorpseClueMenuConfig;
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
        SkinDto corpseSkin;
        // The peek, never the builder: reading the skin for a head icon must not put a body into
        // the world. A corpse whose scene is inactive falls back to the plain head.
        if(clue instanceof PlayerCorpse playerCorpse
                && playerCorpse.getSpawnedNPC() instanceof PacketNPC packetNPC){
            corpseSkin = packetNPC.getSkin();
        } else {
            corpseSkin = null;
        }

        if(corpseSkin == null) {
            return null;
        }

        head.editMeta(meta -> {
            if(meta instanceof SkullMeta skullMeta) {
                PlayerProfile ownerProfile = Bukkit.createProfile(clue.getClueOwnerUniqueIdentifier());

                ownerProfile.setProperty(new ProfileProperty("textures", corpseSkin.value(), corpseSkin.signature()));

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
