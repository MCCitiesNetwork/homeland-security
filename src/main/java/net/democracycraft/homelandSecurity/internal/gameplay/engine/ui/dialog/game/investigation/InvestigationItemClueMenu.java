package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation;

import io.papermc.paper.registry.data.dialog.ActionButton;
import net.democracycraft.democracyLib.api.dialog.Dialog;
import net.democracycraft.democracyLib.api.dialog.DialogButton;
import net.democracycraft.democracyLib.api.dialog.DialogButtonHandler;
import net.democracycraft.democracyLib.api.dialog.factory.DialogContext;
import net.democracycraft.democracyLib.api.dialog.factory.DialogFactory;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.InvestigationManager;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.ItemClue;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.InvestigationClueListMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.InvestigationItemClueMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.clue.ItemClueMenu;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * Detail view of a single item clue, opened by clicking a row in
 * {@link MurderInvestigationClueListMenu}. Title, description, owner info and the item display are
 * inherited from {@link ItemClueMenu}; this menu only adds navigation: Back rebuilds the clue list
 * on the page the clue was opened from, reusing the very same list config the clue was selected in.
 */
@Dialog
public class InvestigationItemClueMenu extends ItemClueMenu<ItemClue, InvestigationItemClueMenuConfig> {

    private final HomelandSecurity plugin;
    private final MurderInvestigation investigation;
    private final InvestigationManager investigationManager;
    private final InvestigationClueListMenuConfig clueListConfig;
    private final String victimName;
    private final int returnPage;
    private final int itemsPerPage;

    public InvestigationItemClueMenu(
            @NotNull ItemClue clue,
            @NotNull InvestigationItemClueMenuConfig config,
            @NotNull HomelandSecurity plugin,
            @NotNull MurderInvestigation investigation,
            @NotNull InvestigationManager investigationManager,
            @NotNull InvestigationClueListMenuConfig clueListConfig,
            @NotNull String victimName,
            int returnPage,
            int itemsPerPage
    ) {
        super(clue, config);
        this.plugin = plugin;
        this.investigation = investigation;
        this.investigationManager = investigationManager;
        this.clueListConfig = clueListConfig;
        this.victimName = victimName;
        this.returnPage = returnPage;
        this.itemsPerPage = itemsPerPage;
    }

    @DialogButton(id = "back", order = 1)
    public ActionButton.Builder getBackButton() {
        return ActionButton.builder(config.getBackButton())
                .width(config.getBackButtonWidth());
    }

    @DialogButtonHandler(buttonId = "back")
    public void handleBack(@NotNull DialogContext context) {
        if (!(context.getAudience() instanceof Player player)) return;

        MurderInvestigationClueListMenu clueListMenu = new MurderInvestigationClueListMenu(
                plugin,
                investigation,
                clueListConfig,
                investigationManager,
                victimName,
                returnPage,
                itemsPerPage
        );

        io.papermc.paper.dialog.Dialog dialog = DialogFactory.create(clueListMenu);
        if (dialog != null) {
            player.showDialog(dialog);
        }
    }
}
