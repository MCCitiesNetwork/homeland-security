package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.audit;

import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.PlainMessageDialogBody;
import net.democracycraft.democracyLib.api.dialog.Dialog;
import net.democracycraft.democracyLib.api.dialog.DialogBody;
import net.democracycraft.democracyLib.api.dialog.DialogButton;
import net.democracycraft.democracyLib.api.dialog.DialogButtonHandler;
import net.democracycraft.democracyLib.api.dialog.factory.DialogContext;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.InvestigationRows;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.audit.AdminInvestigationSearch;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.audit.AdminSearchResolution;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.audit.AdminSearchMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.HomelandSecurityMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation.InvestigationScreens;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.MenuNavigator;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.NavigableMenu;
import net.kyori.adventure.text.event.ClickCallback;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The results of an admin investigation search: the matched cases, each a status-tinted name that
 * opens the case. Paginates, and offers a fresh search input.
 * <p>
 * A {@link NavigableMenu} on the {@link MenuNavigator} trail: opening a case pushes onto it, so the
 * case's own Back returns here rather than closing the dialog. Paging swaps in place; a new search
 * starts a fresh trail.
 */
@Dialog
public class AdminSearchResultMenu extends HomelandSecurityMenu<AdminSearchMenuConfig> implements NavigableMenu {

    private final @NotNull HomelandSecurity plugin;
    private final @NotNull AdminInvestigationSearch type;
    private final @NotNull AdminSearchResolution resolution;
    private final @NotNull String query;
    private final @NotNull List<Investigation<?, ?>> results;
    private final int currentPage;

    private AdminSearchResultMenu(
            @NotNull AdminSearchMenuConfig config,
            @NotNull HomelandSecurity plugin,
            @NotNull AdminInvestigationSearch type,
            @NotNull AdminSearchResolution resolution,
            @NotNull String query,
            @NotNull List<Investigation<?, ?>> results,
            int currentPage
    ) {
        super(config);
        this.plugin = plugin;
        this.type = type;
        this.resolution = resolution;
        this.query = query;
        this.results = results;
        this.currentPage = currentPage;
    }

    /** Opens the results as the start of a fresh navigation trail. */
    public static void open(
            @NotNull HomelandSecurity plugin,
            @NotNull Player viewer,
            @NotNull AdminInvestigationSearch type,
            @NotNull AdminSearchResolution resolution,
            @NotNull String query,
            @NotNull List<Investigation<?, ?>> results,
            int page
    ) {
        MenuNavigator.openRoot(viewer, build(plugin, type, resolution, query, results, page));
    }

    private static @NotNull AdminSearchResultMenu build(
            @NotNull HomelandSecurity plugin,
            @NotNull AdminInvestigationSearch type,
            @NotNull AdminSearchResolution resolution,
            @NotNull String query,
            @NotNull List<Investigation<?, ?>> results,
            int page
    ) {
        int itemsPerPage = new AdminSearchMenuConfig(plugin.getAdminSearchMenuConfig(), Map.of()).getItemsPerPage();
        int total = Math.max(1, (int) Math.ceil((double) results.size() / itemsPerPage));
        int clamped = Math.clamp(page, 0, total - 1);

        Map<String, String> placeholders = new HashMap<>();
        placeholders.put("%type%", type.id());
        placeholders.put("%resolution%", resolution.id());
        placeholders.put("%query%", query);
        placeholders.put("%current_page%", String.valueOf(clamped + 1));
        placeholders.put("%total_pages%", String.valueOf(total));

        return new AdminSearchResultMenu(
                new AdminSearchMenuConfig(plugin.getAdminSearchMenuConfig(), placeholders),
                plugin, type, resolution, query, results, clamped);
    }

    @Override
    public @NotNull NavigableMenu reopen() {
        return build(plugin, type, resolution, query, results, currentPage);
    }

    private int totalPages() {
        return Math.max(1, (int) Math.ceil((double) results.size() / config.getItemsPerPage()));
    }

    @DialogBody(id = "page_info", order = 1)
    public PlainMessageDialogBody getPageInfoBody() {
        return io.papermc.paper.registry.data.dialog.body.DialogBody
                .plainMessage(config.getPageInfo(), config.getPageInfoWidth());
    }

    @DialogButton(id = "result_rows", order = 1)
    public List<ActionButton> getResultRows() {
        if (results.isEmpty()) {
            return List.of(ActionButton.builder(config.getNoResults()).width(config.getResultRowWidth()).build());
        }

        int start = currentPage * config.getItemsPerPage();
        int end = Math.min(start + config.getItemsPerPage(), results.size());

        List<ActionButton> buttons = new ArrayList<>();
        for (Investigation<?, ?> investigation : results.subList(start, end)) {
            buttons.add(ActionButton.builder(InvestigationRows.label(config.getResultRowMiniMessage(), investigation))
                    .width(config.getResultRowWidth())
                    .action(DialogAction.customClick((_, audience) -> {
                        if (audience instanceof Player player) {
                            // Pushed onto the trail, so the case's Back returns to these results.
                            InvestigationScreens.open(player, plugin, investigation, false);
                        }
                    }, ClickCallback.Options.builder().build()))
                    .build());
        }
        return buttons;
    }

    @DialogButton(id = "previous_page", order = 2)
    public ActionButton.Builder getPreviousPageButton() {
        if (currentPage <= 0) {
            return null; // returning null hides the button
        }
        return ActionButton.builder(config.getPreviousPageButton()).width(config.getPageButtonWidth());
    }

    @DialogButtonHandler(buttonId = "previous_page")
    public void handlePreviousPage(@NotNull DialogContext context) {
        if (!(context.getAudience() instanceof Player player)) return;
        MenuNavigator.replace(player, build(plugin, type, resolution, query, results, currentPage - 1));
    }

    @DialogButton(id = "next_page", order = 3)
    public ActionButton.Builder getNextPageButton() {
        if (currentPage >= totalPages() - 1) {
            return null; // returning null hides the button
        }
        return ActionButton.builder(config.getNextPageButton()).width(config.getPageButtonWidth());
    }

    @DialogButtonHandler(buttonId = "next_page")
    public void handleNextPage(@NotNull DialogContext context) {
        if (!(context.getAudience() instanceof Player player)) return;
        MenuNavigator.replace(player, build(plugin, type, resolution, query, results, currentPage + 1));
    }

    @DialogButton(id = "new_search", order = 4)
    public ActionButton.Builder getNewSearchButton() {
        return ActionButton.builder(config.getNewSearchButton()).width(config.getNewSearchButtonWidth());
    }

    @DialogButtonHandler(buttonId = "new_search")
    public void handleNewSearch(@NotNull DialogContext context) {
        if (!(context.getAudience() instanceof Player player)) return;
        // Leaving the trail for a fresh input; the next search opens a new root.
        MenuNavigator.forget(player);
        AdminSearchMenu.open(plugin, player, type, resolution);
    }
}
