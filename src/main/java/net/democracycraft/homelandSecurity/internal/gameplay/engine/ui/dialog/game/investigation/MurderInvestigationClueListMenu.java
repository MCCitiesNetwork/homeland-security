package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation;

import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.body.PlainMessageDialogBody;
import net.democracycraft.democracyLib.api.dialog.Dialog;
import net.democracycraft.democracyLib.api.dialog.DialogBody;
import net.democracycraft.democracyLib.api.dialog.DialogButton;
import net.democracycraft.democracyLib.api.dialog.DialogButtonHandler;
import net.democracycraft.democracyLib.api.dialog.factory.DialogContext;
import net.democracycraft.democracyLib.api.dialog.factory.DialogFactory;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.InvestigationManager;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.Clue;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.InvestigationClueListMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.MurderInvestigationMenuConfig;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Menu that displays a paginated list of clues for a murder investigation.
 * Maintains the resolved victim name to properly navigate back to MurderInvestigationDetailMenu.
 */
@Dialog
public class MurderInvestigationClueListMenu extends InvestigationMenu<MurderInvestigation, InvestigationClueListMenuConfig> {

    private final HomelandSecurity plugin;
    private final InvestigationManager investigationManager;
    private final String victimName;
    private final List<Clue<?>> clues;
    private final int currentPage;
    private final int itemsPerPage;

    public MurderInvestigationClueListMenu(
            @NotNull HomelandSecurity plugin,
            @NotNull MurderInvestigation investigation,
            @NotNull InvestigationClueListMenuConfig config,
            @NotNull InvestigationManager investigationManager,
            @NotNull String victimName,
            int currentPage,
            int itemsPerPage) {
        super(investigation, config);
        this.plugin = plugin;
        this.investigationManager = investigationManager;
        this.victimName = victimName;
        this.clues = new ArrayList<>(investigation.getClues());
        this.currentPage = currentPage;
        this.itemsPerPage = itemsPerPage;
    }

    private int getTotalPages() {
        return Math.max(1, (int) Math.ceil((double) clues.size() / itemsPerPage));
    }

    private List<Clue<?>> getCurrentPageClues() {
        int start = currentPage * itemsPerPage;
        int end = Math.min(start + itemsPerPage, clues.size());
        if (start >= clues.size()) {
            return List.of();
        }
        return clues.subList(start, end);
    }

    @DialogBody(id = "clue_list_info", order = 4)
    public PlainMessageDialogBody getClueListInfo() {
        String info = "Page " + (currentPage + 1) + " of " + getTotalPages() + " | Total clues: " + clues.size();
        return io.papermc.paper.registry.data.dialog.body.DialogBody.plainMessage(Component.text(info));
    }

    @DialogButton(id = "previous_page", order = 1)
    public ActionButton.Builder getPreviousPageButton() {
        return ActionButton.builder(config.getPreviousPageButton())
                .width(config.getPreviousPageButtonWidth());
    }

    @DialogButtonHandler(buttonId = "previous_page")
    public void handlePreviousPage(@NotNull DialogContext context) {
        if (!(context.getAudience() instanceof Player player)) return;

        if (currentPage > 0) {
            MurderInvestigationClueListMenu previousPageMenu = new MurderInvestigationClueListMenu(
                    plugin,
                    investigation,
                    config,
                    investigationManager,
                    victimName,
                    currentPage - 1,
                    itemsPerPage
            );
            io.papermc.paper.dialog.Dialog dialog = DialogFactory.create(previousPageMenu);
            if (dialog != null) {
                player.showDialog(dialog);
            }
        } else {
            player.sendMessage(Component.text("You are on the first page.").color(NamedTextColor.RED));
        }
    }

    @DialogButton(id = "next_page", order = 2)
    public ActionButton.Builder getNextPageButton() {
        return ActionButton.builder(config.getNextPageButton())
                .width(config.getNextPageButtonWidth());
    }

    @DialogButtonHandler(buttonId = "next_page")
    public void handleNextPage(@NotNull DialogContext context) {
        if (!(context.getAudience() instanceof Player player)) return;

        if (currentPage < getTotalPages() - 1) {
            MurderInvestigationClueListMenu nextPageMenu = new MurderInvestigationClueListMenu(
                    plugin,
                    investigation,
                    config,
                    investigationManager,
                    victimName,
                    currentPage + 1,
                    itemsPerPage
            );
            io.papermc.paper.dialog.Dialog dialog = DialogFactory.create(nextPageMenu);
            if (dialog != null) {
                player.showDialog(dialog);
            }
        } else {
            player.sendMessage(Component.text("You are on the last page.").color(NamedTextColor.RED));
        }
    }

    @DialogButton(id = "back", order = 4)
    public ActionButton.Builder getBackButton() {
        return ActionButton.builder(config.getBackButton())
                .width(config.getBackButtonWidth());
    }

    @DialogButtonHandler(buttonId = "back")
    public void handleBack(@NotNull DialogContext context) {
        if (!(context.getAudience() instanceof Player player)) return;

        Map<String, String> placeholders = MurderInvestigationMenu.createPlaceholders(investigation, victimName);
        MurderInvestigationMenuConfig detailConfig = new MurderInvestigationMenuConfig(
                plugin.getInvestigationMenuConfigProvider().getMurderInvestigationDetailMenuConfig(),
                placeholders
        );
        MurderInvestigationMenu detailMenu = new MurderInvestigationMenu(
                plugin,
                investigation,
                detailConfig,
                investigationManager,
                victimName
        );

        io.papermc.paper.dialog.Dialog dialog = DialogFactory.create(detailMenu);
        if (dialog != null) {
            player.showDialog(dialog);
        }
    }
}
