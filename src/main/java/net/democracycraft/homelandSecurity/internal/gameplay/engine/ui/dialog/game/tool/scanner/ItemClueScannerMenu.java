package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.tool.scanner;

import io.papermc.paper.registry.data.dialog.ActionButton;
import net.democracycraft.democracyLib.api.dialog.Dialog;
import net.democracycraft.democracyLib.api.dialog.DialogButton;
import net.democracycraft.democracyLib.api.dialog.DialogButtonHandler;
import net.democracycraft.democracyLib.api.dialog.factory.DialogContext;
import net.democracycraft.democracyLib.api.dialog.factory.DialogFactory;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.ItemClue;
import net.democracycraft.homelandSecurity.api.gameplay.tool.scanner.InvestigationScanner;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.tool.scanner.ItemClueScannerMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.clue.ItemClueMenu;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Iterator;
import java.util.Optional;

@Dialog
public class ItemClueScannerMenu extends ItemClueMenu<ItemClue, ItemClueScannerMenuConfig> {
    private final Iterator<ItemClue> itemClueIterator;


    private final InvestigationScanner investigationScanner;


    public ItemClueScannerMenu(ItemClue clue, ItemClueScannerMenuConfig config, Iterator<ItemClue> itemClueIterator, InvestigationScanner investigationScanner) {
        super(clue, config);
        this.itemClueIterator = itemClueIterator;

        this.investigationScanner = investigationScanner;
    }

    @DialogButton(id = "next_available_clue", order = 1)
    public ActionButton.Builder getNextAvailableClueButton() {
        return ActionButton.builder(config.getNextAvailableClueButtonLabel())
                .width(config.getNextAvailableClueButtonWidth());
    }

    @DialogButton(id = "scan_clue", order = 2)
    public ActionButton.Builder getScanClueButton() {
        return ActionButton.builder(config.getScanClueButtonLabel())
                .width(config.getScanClueButtonWidth());
    }

    @DialogButtonHandler(buttonId = "scan_clue")
    public void onScanClueButtonClicked(DialogContext context) {

        Optional<Investigation<?,?>> optionalInvestigation = investigationScanner.scanClue(clue);

        if (optionalInvestigation.isPresent()) {
            Investigation<?,?> clueInvestigation = optionalInvestigation.get();
            if(context.getAudience() instanceof Player player){
                player.sendMessage(Component.text("this clue is part of investigation: ").append(clueInvestigation.getTitle()));
            }

        }
    }

    @DialogButtonHandler(buttonId = "next_available_clue")
    public void onNextAvailableClueButtonClicked(@NotNull DialogContext context) {
        if (context.getAudience() instanceof Player player) {
            if(itemClueIterator.hasNext()){
                ItemClue nextClue = itemClueIterator.next();
                ItemClueScannerMenu nextMenu = new ItemClueScannerMenu(nextClue, config, itemClueIterator, investigationScanner);
                player.showDialog(DialogFactory.create(nextMenu));
            }
        }
    }

}
