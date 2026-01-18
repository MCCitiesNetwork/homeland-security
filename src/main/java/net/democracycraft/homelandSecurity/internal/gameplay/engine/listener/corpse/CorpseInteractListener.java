package net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.corpse;

import io.papermc.paper.dialog.Dialog;
import net.democracycraft.democracyLib.api.dialog.factory.DialogFactory;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.corpse.Corpse;
import net.democracycraft.homelandSecurity.api.gameplay.engine.events.corpse.HomelandSecurityCorpseInteractEvent;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.game.ClueSearchInitMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.ClueSearchInitMenu;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.scheduler.BukkitRunnable;
import org.jetbrains.annotations.NotNull;
import org.jspecify.annotations.NonNull;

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
        Component corpseName = corpse.getKeyedDescribable().describable().name();


        api.getMojangService().getSkin(corpse.getClueOwnerUniqueIdentifier()).thenAccept(skinDto -> {
            ClueSearchInitMenuConfig menuConfig = new ClueSearchInitMenuConfig(
                    Component.text("Corpse clue", NamedTextColor.AQUA),
                    (corpseName).color(NamedTextColor.RED).append(Component.text("'s Corpse", NamedTextColor.GRAY)),
                    200,
                    200,
                    Component.text("¡Start the search to get all the clues!", NamedTextColor.GRAY),
                    Component.text("Clue Search Menu"),
                    skinDto,
                    20,
                    20,
                    Component.text("Start Search"),
                    Component.text("Begin searching for clues related to this ").append(Component.text("corpse", NamedTextColor.RED)),
                    200
            );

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
