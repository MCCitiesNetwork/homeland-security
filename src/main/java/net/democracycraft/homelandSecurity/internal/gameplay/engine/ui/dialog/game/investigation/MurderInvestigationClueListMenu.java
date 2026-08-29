package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation;

import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.PlainMessageDialogBody;
import net.democracycraft.democracyLib.api.dialog.Dialog;
import net.democracycraft.democracyLib.api.dialog.DialogBody;
import net.democracycraft.democracyLib.api.dialog.DialogButton;
import net.democracycraft.democracyLib.api.dialog.DialogButtonHandler;
import net.democracycraft.democracyLib.api.dialog.factory.DialogContext;
import net.democracycraft.democracyLib.api.dialog.factory.DialogFactory;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.corpse.Corpse;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.InvestigationManager;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.Clue;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.ItemClue;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.InvestigationClueListMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.InvestigationCorpseClueMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.InvestigationItemClueMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.InvestigationMenuConfigProvider;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.MurderInvestigationMenuConfig;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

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

    private @NotNull List<Clue<?>> getCurrentPageClues() {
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

    @DialogButton(id = "clue_items", order = 3)
    public List<ActionButton> getClueButtons() {
        List<Clue<?>> pageClues = getCurrentPageClues();

        if (pageClues.isEmpty()) {
            return List.of(
                    ActionButton.builder(config.getNoCluesMessage())
                            .width(config.getClueItemButtonWidth())
                            .build()
            );
        }

        List<ActionButton> buttons = new ArrayList<>();
        for (Clue<?> clue : pageClues) {
            Component clueName = clue.getKeyedDescribable().getName();
            String clueType = clue.getClass().getSimpleName();

            Component buttonLabel = Component.text()
                    .append(clueName)
                    .append(Component.text(" [" + clueType + "]", NamedTextColor.GRAY))
                    .build();

            UUID clueId = clue.getUniqueIdentifier();

            buttons.add(
                    ActionButton.builder(buttonLabel)
                            .width(config.getClueItemButtonWidth())
                            .action(DialogAction.customClick((_, audience) -> {
                                if (audience instanceof Player player) {
                                    Clue<?> selectedClue = investigation.getClueManager().getClue(clueId);
                                    if (selectedClue != null) {
                                        openClueDetail(player, selectedClue);
                                    }
                                }
                            }, ClickCallback.Options.builder().build()))
                            .build()
            );
        }

        return buttons;
    }

    /**
     * Opens the detail view matching the concrete type of the clue, with every value of that clue
     * pre-bound as a config placeholder. The detail menu keeps the current page and the list config
     * so its Back button lands back on exactly this screen.
     *
     * @param viewer the player clicking the clue row
     * @param clue   the clue the row stands for
     */
    private void openClueDetail(@NotNull Player viewer, @NotNull Clue<?> clue) {
        PlainTextComponentSerializer plainText = PlainTextComponentSerializer.plainText();
        Location location = clue.getLocation();

        Map<String, String> cluePlaceholders = new HashMap<>();
        cluePlaceholders.put("%investigation_title%", plainText.serialize(investigation.getTitle()));
        cluePlaceholders.put("%victim_name%", victimName);
        cluePlaceholders.put("%clue_name%", plainText.serialize(clue.getKeyedDescribable().getName()));
        cluePlaceholders.put("%clue_description%", plainText.serialize(clue.getKeyedDescribable().getDescription()));
        cluePlaceholders.put("%clue_type%", clue.getClass().getSimpleName());
        cluePlaceholders.put("%location%", location.getBlockX() + ", " + location.getBlockY() + ", " + location.getBlockZ());

        InvestigationMenuConfigProvider configProvider = plugin.getInvestigationMenuConfigProvider();

        Object detailMenu;
        if (clue instanceof ItemClue itemClue) {
            detailMenu = new InvestigationItemClueMenu(
                    itemClue,
                    new InvestigationItemClueMenuConfig(configProvider.getInvestigationItemClueMenuConfig(), cluePlaceholders),
                    plugin,
                    investigation,
                    investigationManager,
                    config,
                    victimName,
                    currentPage,
                    itemsPerPage
            );
        } else if (clue instanceof Corpse<?> corpse) {
            detailMenu = new InvestigationCorpseClueMenu<>(
                    corpse,
                    new InvestigationCorpseClueMenuConfig(configProvider.getInvestigationCorpseClueMenuConfig(), cluePlaceholders),
                    investigation,
                    plugin,
                    investigationManager,
                    config,
                    victimName,
                    currentPage,
                    itemsPerPage
            );
        } else {
            viewer.sendMessage(Component.text("This clue type has no detail view.", NamedTextColor.RED));
            return;
        }

        io.papermc.paper.dialog.Dialog dialog = DialogFactory.create(detailMenu);
        if (dialog != null) {
            viewer.showDialog(dialog);
        }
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

        Map<String, String> placeholders = investigation.getPlaceholders();
        placeholders.put("%victim_name%", victimName); // Ensure victim name is included for the detail menu
        MurderInvestigationMenuConfig detailConfig = new MurderInvestigationMenuConfig(
                plugin.getInvestigationMenuConfigProvider().getMurderInvestigationDetailMenuConfig(),
                placeholders
        );
        MurderInvestigationMenu detailMenu = new MurderInvestigationMenu(
                plugin,
                investigation,
                detailConfig,
                investigationManager,
                victimName,
                player
        );

        io.papermc.paper.dialog.Dialog dialog = DialogFactory.create(detailMenu);
        if (dialog != null) {
            player.showDialog(dialog);
        }
    }
}
