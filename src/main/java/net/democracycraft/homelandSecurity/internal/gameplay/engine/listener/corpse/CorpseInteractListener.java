package net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.corpse;

import io.papermc.paper.dialog.Dialog;
import net.democracycraft.democracyLib.api.dialog.factory.DialogFactory;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.corpse.Corpse;
import net.democracycraft.homelandSecurity.api.gameplay.engine.events.corpse.HomelandSecurityCorpseInteractEvent;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.game.ClueSearchInitMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.search.ClueSearchInitMenu;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.scheduler.BukkitRunnable;
import org.jetbrains.annotations.NotNull;
import org.jspecify.annotations.NonNull;

import java.util.Map;

public class CorpseInteractListener implements Listener {

    private final HomelandSecurity api;

    public CorpseInteractListener(HomelandSecurity api) {
        this.api = api;
    }

    @EventHandler
    public void onCorpseInteract(@NonNull HomelandSecurityCorpseInteractEvent event) {
        MurderInvestigation investigation = event.getInvestigation();
        Player player = event.getPlayer();
        openClueSearchMenu(investigation, player);
    }

    private void openClueSearchMenu(@NonNull MurderInvestigation investigation, @NotNull Player player) {
        Corpse<?> corpse = investigation.getCorpse();
        Component corpseName = corpse.getKeyedDescribable().getName();


        api.getMojangService().getSkin(corpse.getClueOwnerUniqueIdentifier()).thenAccept(skinDto -> {
            if(skinDto == null){
                player.sendMessage(Component.text("Could not retrieve skin data for corpse clue.", NamedTextColor.RED));
                return;
            }
            Map<String, String> placeholders = investigation.getPlaceholders();
            placeholders.put("%player%", PlainTextComponentSerializer.plainText().serialize(corpseName));
            placeholders.put("%clue_name%", PlainTextComponentSerializer.plainText().serialize(corpse.getKeyedDescribable().getName()));
            placeholders.put("%clue_description%", PlainTextComponentSerializer.plainText().serialize(corpse.getKeyedDescribable().getDescription()));
            placeholders.put("%owner_name%", PlainTextComponentSerializer.plainText().serialize(corpse.getKeyedDescribable().getName()));

            ClueSearchInitMenuConfig menuConfig = new ClueSearchInitMenuConfig(api.getClueSearchInitMenuConfig(), placeholders);


            new BukkitRunnable(){
                @Override
                public void run() {
                    Dialog menu = DialogFactory.create(new ClueSearchInitMenu<>(corpse, menuConfig, investigation));
                    player.showDialog(menu);
                }
            }.runTask(api);

        });
    }

}
