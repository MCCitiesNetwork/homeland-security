package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.search;

import io.papermc.paper.registry.data.dialog.ActionButton;
import net.democracycraft.democracyLib.api.dialog.Dialog;
import net.democracycraft.democracyLib.api.dialog.DialogButton;
import net.democracycraft.democracyLib.api.dialog.DialogButtonHandler;
import net.democracycraft.democracyLib.api.dialog.factory.DialogContext;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.internal.util.message.Messages;
import net.democracycraft.homelandSecurity.internal.util.message.MessageKeys;
import net.democracycraft.homelandSecurity.api.gameplay.corpse.Corpse;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.InvestigationStatus;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
import net.democracycraft.homelandSecurity.internal.data.config.minigame.GeneratedMurderClueCaptureMinigameConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.game.ClueSearchInitMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.clue.CorpseClueMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.minigame.clue.MurderClueCaptureMinigame;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

@Dialog
public class ClueSearchInitMenu<CorpseType extends Corpse<?>> extends CorpseClueMenu<CorpseType, ClueSearchInitMenuConfig> {

    public ClueSearchInitMenu(
            @NotNull CorpseType clue,
            @NotNull ClueSearchInitMenuConfig config,
            @NotNull MurderInvestigation investigation
    ) {
        super(clue, config, investigation);
    }

    /**
     * The way out. Clicking a corpse opens this, and looking at a body must not be a commitment to
     * searching it.
     */
    @DialogButton(id = "close", order = 10)
    public ActionButton.Builder getCloseButton() {
        return ActionButton.builder(config.getCloseButton()).width(config.getCloseButtonWidth());
    }

    @DialogButtonHandler(buttonId = "close")
    public void handleCloseButtonClick(@NotNull DialogContext context) {
        if (context.getAudience() instanceof Player player) {
            player.closeDialog();
        }
    }

    @DialogButton(id = "start_search", order = 1)
    public ActionButton.Builder getStartSearchButton() {
        return ActionButton.builder(config.getStartSearchButtonLabel())
                .tooltip(config.getStartSearchButtonTooltip())
                .width(config.getStartSearchButtonWidth());
    }

    @DialogButtonHandler(buttonId = "start_search")
    public void handleStartSearchButtonClick(@NotNull DialogContext context) {
        if(this.investigation.getStatus().equals(InvestigationStatus.SEARCHED)) {
            Messages.send(context.getAudience(), MessageKeys.SEARCH_ALREADY_SEARCHED);
            return;
        }

        if (context.getAudience() instanceof Player player) {
            HomelandSecurity plugin = HomelandSecurity.getInstance();

            // Check if player is already in a minigame
            if (plugin.getMinigameManager().isInMinigame(player)) {
                Messages.send(player, MessageKeys.SEARCH_ALREADY_IN_MINIGAME);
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
