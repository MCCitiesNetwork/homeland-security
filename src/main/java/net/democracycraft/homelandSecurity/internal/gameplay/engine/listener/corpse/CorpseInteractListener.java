package net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.corpse;

import io.papermc.paper.dialog.Dialog;
import net.democracycraft.democracyLib.api.dialog.factory.DialogFactory;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.corpse.Corpse;
import net.democracycraft.homelandSecurity.api.gameplay.engine.events.corpse.HomelandSecurityCorpseInteractEvent;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.InvestigationStatus;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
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

import java.util.Map;

public class CorpseInteractListener implements Listener {

    private final HomelandSecurity api;

    public CorpseInteractListener(HomelandSecurity api) {
        this.api = api;
    }

    @EventHandler
    public void onCorpseInteract(@NotNull HomelandSecurityCorpseInteractEvent event) {
        MurderInvestigation investigation = event.getInvestigation();
        Player player = event.getPlayer();
        openClueSearchMenu(investigation, player);
    }

    /**
     * Builds the explanation for why a corpse cannot be searched right now.
     * <p>
     * Only a claimed case can be searched, so an unreported crime and a reported-but-unclaimed one
     * need different advice: the first has to be called in, the second is waiting for a detective to
     * take it from the emergency reports menu.
     */
    private @NotNull Component notSearchableMessage(@NotNull InvestigationStatus status) {
        return switch (status) {
            case NOT_REPORTED -> Component.text("You cannot search this corpse yet. It has not been reported. ", NamedTextColor.RED)
                    .append(Component.text("You can report it using [/911]", NamedTextColor.AQUA));
            case REPORTED -> Component.text("No detective has taken this case yet. Claim it from the emergency reports first.", NamedTextColor.RED);
            case SEARCHED -> Component.text("This investigation has already been searched!", NamedTextColor.RED);
            case SOLVED -> Component.text("This case has already been solved.", NamedTextColor.RED);
            case COLD -> Component.text("This case has gone cold.", NamedTextColor.RED);
            default -> Component.text("You cannot search this corpse right now.", NamedTextColor.RED);
        };
    }

    private void openClueSearchMenu(@NotNull MurderInvestigation investigation, @NotNull Player player) {
        Corpse<?> corpse = investigation.getCorpse();
        Component corpseName = corpse.getKeyedDescribable().getName();

        if(HomelandSecurityPermission.DETECTIVE.has(player)){
            if(!investigation.isDetective(player.getUniqueId())){
                player.sendMessage(Component.text("You are not the detective for this investigation", NamedTextColor.RED));
                return;
            }
        }else{
            player.sendMessage(Component.text("You do not have permission to search this corpse", NamedTextColor.RED));
            return;
        }


        // No skin lookup here: the search menu never used it, and gating on it dead-ended every
        // corpse whose owner has no Mojang skin - which is every pet corpse.
        {
            Map<String, String> placeholders = investigation.getPlaceholders();
            placeholders.put("%player%", PlainTextComponentSerializer.plainText().serialize(corpseName));
            placeholders.put("%clue_name%", PlainTextComponentSerializer.plainText().serialize(corpse.getKeyedDescribable().getName()));
            placeholders.put("%clue_description%", PlainTextComponentSerializer.plainText().serialize(corpse.getKeyedDescribable().getDescription()));
            placeholders.put("%owner_name%", PlainTextComponentSerializer.plainText().serialize(corpse.getKeyedDescribable().getName()));

            ClueSearchInitMenuConfig menuConfig = new ClueSearchInitMenuConfig(api.getClueSearchInitMenuConfig(), placeholders);

            if(!investigation.getStatus().isSearchable()){
                player.sendMessage(notSearchableMessage(investigation.getStatus()));
                return;
            }

            new BukkitRunnable(){
                @Override
                public void run() {
                    if(investigation.getStatus().equals(InvestigationStatus.SEARCHED)) {
                       player.sendMessage(Component.text("This investigation has already been searched!", NamedTextColor.RED));
                       return;
                    }

                    Dialog menu = DialogFactory.create(new ClueSearchInitMenu<>(corpse, menuConfig, investigation));
                    if (menu == null) {
                        player.sendMessage(Component.text("Could not open the clue search menu.", NamedTextColor.RED));
                        return;
                    }
                    player.showDialog(menu);
                }
            }.runTask(api);
        }
    }

}
