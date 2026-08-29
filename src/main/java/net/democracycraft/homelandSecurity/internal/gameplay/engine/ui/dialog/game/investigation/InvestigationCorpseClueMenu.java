package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation;

import io.papermc.paper.registry.data.dialog.ActionButton;
import net.democracycraft.democracyLib.api.dialog.Dialog;
import net.democracycraft.democracyLib.api.dialog.DialogButton;
import net.democracycraft.democracyLib.api.dialog.DialogButtonHandler;
import net.democracycraft.democracyLib.api.dialog.factory.DialogContext;
import net.democracycraft.democracyLib.api.dialog.factory.DialogFactory;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.corpse.Corpse;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.InvestigationManager;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.InvestigationClueListMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.InvestigationCorpseClueMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.clue.CorpseClueMenu;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * Detail view of a single corpse clue, opened by clicking a row in
 * {@link MurderInvestigationClueListMenu}. Title, description, owner info and the corpse head
 * display are inherited from {@link CorpseClueMenu}; this menu only adds navigation: Back rebuilds
 * the clue list on the page the clue was opened from, reusing the very same list config the clue
 * was selected in.
 *
 * @param <CorpseType> the corpse clue being displayed
 */
@Dialog
public class InvestigationCorpseClueMenu<CorpseType extends Corpse<?>> extends CorpseClueMenu<CorpseType, InvestigationCorpseClueMenuConfig> {

    private final HomelandSecurity plugin;
    private final InvestigationManager investigationManager;
    private final InvestigationClueListMenuConfig clueListConfig;
    private final String victimName;
    private final int returnPage;
    private final int itemsPerPage;

    public InvestigationCorpseClueMenu(
            @NotNull CorpseType clue,
            @NotNull InvestigationCorpseClueMenuConfig config,
            @NotNull MurderInvestigation investigation,
            @NotNull HomelandSecurity plugin,
            @NotNull InvestigationManager investigationManager,
            @NotNull InvestigationClueListMenuConfig clueListConfig,
            @NotNull String victimName,
            int returnPage,
            int itemsPerPage
    ) {
        super(clue, config, investigation);
        this.plugin = plugin;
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
