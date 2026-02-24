package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation;

import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import net.democracycraft.democracyLib.api.dialog.Dialog;
import net.democracycraft.democracyLib.api.dialog.DialogButton;
import net.democracycraft.democracyLib.api.dialog.DialogButtonHandler;
import net.democracycraft.democracyLib.api.dialog.factory.DialogContext;
import net.democracycraft.democracyLib.api.dialog.factory.DialogFactory;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.InvestigationManager;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.InvestigationDetailMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.InvestigationListMenuConfig;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Menu that displays a paginated list of all investigations.
 * Allows navigation between pages, selection of individual investigations, and search functionality.
 */
@Dialog
public class InvestigationListMenu extends InvestigationMenu<Investigation<?, ?>, InvestigationListMenuConfig> {

    private static final String SEARCH_INPUT_KEY = "investigation_search";

    private final HomelandSecurity plugin;
    private final InvestigationManager investigationManager;
    private final List<Investigation<?, ?>> investigations;
    private final int currentPage;
    private final int itemsPerPage;
    private final @Nullable String searchQuery;

    public InvestigationListMenu(
            @NotNull HomelandSecurity plugin,
            @NotNull InvestigationManager investigationManager,
            @NotNull InvestigationListMenuConfig config,
            int currentPage,
            int itemsPerPage,
            @Nullable String searchQuery) {
        super(null, config);
        this.plugin = plugin;
        this.investigationManager = investigationManager;
        this.currentPage = currentPage;
        this.itemsPerPage = itemsPerPage;
        this.searchQuery = searchQuery;

        // Filter investigations based on search query
        List<Investigation<?, ?>> allInvestigations = new ArrayList<>(investigationManager.getInvestigations());
        if (searchQuery != null && !searchQuery.isBlank()) {
            String lowerQuery = searchQuery.toLowerCase();
            this.investigations = allInvestigations.stream()
                    .filter(inv -> {
                        String title = PlainTextComponentSerializer.plainText().serialize(inv.getTitle());
                        return title.toLowerCase().contains(lowerQuery);
                    })
                    .toList();
        } else {
            this.investigations = allInvestigations;
        }
    }

    public InvestigationListMenu(
            @NotNull HomelandSecurity plugin,
            @NotNull InvestigationManager investigationManager,
            @NotNull InvestigationListMenuConfig config) {
        this(plugin, investigationManager, config, 0, 5, null);
    }

    private int getTotalPages() {
        return Math.max(1, (int) Math.ceil((double) investigations.size() / itemsPerPage));
    }

    private List<Investigation<?, ?>> getCurrentPageInvestigations() {
        int start = currentPage * itemsPerPage;
        int end = Math.min(start + itemsPerPage, investigations.size());
        if (start >= investigations.size()) {
            return List.of();
        }
        return investigations.subList(start, end);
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
            InvestigationListMenu previousPageMenu = new InvestigationListMenu(
                    plugin,
                    investigationManager,
                    config,
                    currentPage - 1,
                    itemsPerPage,
                    searchQuery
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
            InvestigationListMenu nextPageMenu = new InvestigationListMenu(
                    plugin,
                    investigationManager,
                    config,
                    currentPage + 1,
                    itemsPerPage,
                    searchQuery
            );
            io.papermc.paper.dialog.Dialog dialog = DialogFactory.create(nextPageMenu);
            if (dialog != null) {
                player.showDialog(dialog);
            }
        } else {
            player.sendMessage(Component.text("You are on the last page.").color(NamedTextColor.RED));
        }
    }

    // Returns a list of buttons, one for each investigation on the current page
    @DialogButton(id = "investigation_items", order = 3)
    public List<ActionButton> getInvestigationButtons() {
        List<Investigation<?, ?>> pageItems = getCurrentPageInvestigations();

        if (pageItems.isEmpty()) {
            return List.of(
                    ActionButton.builder(config.getNoInvestigationsMessage())
                            .width(config.getInvestigationItemButtonWidth())
                            .build()
            );
        }

        List<ActionButton> buttons = new ArrayList<>();
        for (Investigation<?, ?> inv : pageItems) {
            String title = PlainTextComponentSerializer.plainText().serialize(inv.getTitle());
            String status = inv.getStatus().name();

            Component buttonLabel = Component.text()
                    .append(Component.text(title, NamedTextColor.YELLOW))
                    .append(Component.text(" [" + status + "]", NamedTextColor.GRAY))
                    .build();

            Investigation<?, ?> capturedInv = inv;

            buttons.add(
                    ActionButton.builder(buttonLabel)
                            .width(config.getInvestigationItemButtonWidth())
                            .action(DialogAction.customClick((response, audience) -> {
                                if (audience instanceof Player player) {
                                    openInvestigationDetail(player, capturedInv);
                                }
                            }, ClickCallback.Options.builder().build()))
                            .build()
            );
        }

        return buttons;
    }

    private void openInvestigationDetail(@NotNull Player player, @NotNull Investigation<?, ?> investigation) {
        Map<String, String> placeholders = investigation.getPlaceholders();

        InvestigationDetailMenuConfig detailConfig = new InvestigationDetailMenuConfig(
                plugin.getInvestigationMenuConfigProvider().getInvestigationDetailMenuConfig(),
                placeholders
        );
        InvestigationDetailMenu detailMenu = new InvestigationDetailMenu(
                plugin,
                investigation,
                detailConfig,
                investigationManager
        );

        io.papermc.paper.dialog.Dialog dialog = DialogFactory.create(detailMenu);
        if (dialog != null) {
            player.showDialog(dialog);
        }
    }
}

