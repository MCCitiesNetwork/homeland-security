package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.search;

import io.papermc.paper.registry.data.dialog.ActionButton;
import net.democracycraft.democracyLib.api.dialog.Dialog;
import net.democracycraft.democracyLib.api.dialog.DialogButton;
import net.democracycraft.democracyLib.api.dialog.DialogButtonHandler;
import net.democracycraft.democracyLib.api.dialog.factory.DialogContext;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.corpse.Corpse;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
import net.democracycraft.homelandSecurity.api.gameplay.scene.MurderCrimeScene;
import net.democracycraft.homelandSecurity.internal.data.config.minigame.GeneratedMurderClueCaptureMinigameConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.game.ClueSearchInitMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.clue.CorpseClueMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.minigame.clue.MurderClueCaptureMinigame;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;
import org.jspecify.annotations.NonNull;

@Dialog
public class ClueSearchInitMenu<CorpseType extends Corpse<?>> extends CorpseClueMenu<CorpseType, ClueSearchInitMenuConfig> {

    public ClueSearchInitMenu(CorpseType clue, ClueSearchInitMenuConfig config, MurderInvestigation investigation) {
        super(clue, config, investigation);
    }

    @DialogButton(id = "start_search", order = 1)
    public ActionButton.Builder getStartSearchButton() {
        return ActionButton.builder(config.getStartSearchButtonLabel())
                .tooltip(config.getStartSearchButtonTooltip())
                .width(config.getStartSearchButtonWidth());
    }

    @DialogButtonHandler(buttonId = "start_search")
    public void handleStartSearchButtonClick(@NonNull DialogContext context) {
        if (context.getAudience() instanceof Player player) {
            HomelandSecurity plugin = HomelandSecurity.getInstance();

            // Check if player is already in a minigame
            if (plugin.getMinigameManager().isInMinigame(player)) {
                player.sendMessage(Component.text("You are already in a minigame!", NamedTextColor.RED));
                return;
            }

            // Get minigame config
            GeneratedMurderClueCaptureMinigameConfig minigameConfig = plugin.getMurderClueCaptureMinigameConfig();

            // Create and start the minigame
            MurderClueCaptureMinigame minigame = new MurderClueCaptureMinigame(
                    plugin,
                    player,
                    investigation,
                    minigameConfig
            );

            minigame.start();
            player.closeInventory();
        }
    }
}
