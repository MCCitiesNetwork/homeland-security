package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.audit;

import io.papermc.paper.registry.data.dialog.body.DialogBody;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.InvestigationRows;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.audit.AdminInvestigationSearch;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.audit.AdminSearchResolution;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.DialogStyle;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenText;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.audit.AdminSearchMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation.CaseScreens;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.list.ListRow;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.list.ListScreen;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.list.ListView;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.ButtonRole;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.MenuButton;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.MenuDialogs;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.MenuNavigator;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The cases a search found, a page at a time, in the order the search found them.
 * <p>
 * Opened from the search form it sits on top of it, so Back and New Search return to the form with
 * the same player filled in. Opened by the typed command it is a root, and New Search swaps it for
 * the form with the player filled in. Opening a case pushes onto the trail, so the case's Back
 * returns here. Paging swaps in place.
 */
public class AdminSearchResultMenu extends ListScreen<Investigation<?, ?>> {

    private final @NotNull HomelandSecurity plugin;
    private final @NotNull AdminInvestigationSearch type;
    private final @NotNull AdminSearchResolution resolution;
    private final @NotNull String playerName;
    private final @NotNull List<Investigation<?, ?>> results;
    private final @NotNull AdminSearchMenuConfig text;

    private AdminSearchResultMenu(
            @NotNull HomelandSecurity plugin,
            @NotNull Player viewer,
            @NotNull AdminInvestigationSearch type,
            @NotNull AdminSearchResolution resolution,
            @NotNull String playerName,
            @NotNull List<Investigation<?, ?>> results,
            @NotNull ListView view
    ) {
        super(plugin::getDialogStyle, viewer, view);
        this.plugin = plugin;
        this.type = type;
        this.resolution = resolution;
        this.playerName = playerName;
        this.results = results;
        this.text = new AdminSearchMenuConfig(plugin.getAdminSearchMenuConfig(), Map.of("%player_name%", playerName));
    }

    /** The results on their first page, for {@code AdminSearches} to open. */
    public static @NotNull AdminSearchResultMenu of(
            @NotNull HomelandSecurity plugin,
            @NotNull Player viewer,
            @NotNull AdminInvestigationSearch type,
            @NotNull AdminSearchResolution resolution,
            @NotNull String playerName,
            @NotNull List<Investigation<?, ?>> results
    ) {
        return new AdminSearchResultMenu(plugin, viewer, type, resolution, playerName, List.copyOf(results),
                ListView.FIRST);
    }

    @Override
    protected @NotNull Collection<Investigation<?, ?>> items() {
        return results;
    }

    @Override
    protected @NotNull ListScreen<Investigation<?, ?>> at(@NotNull ListView view) {
        return new AdminSearchResultMenu(plugin, viewer, type, resolution, playerName, results, view);
    }

    @Override
    protected @NotNull ScreenText<?> text() {
        return text;
    }

    @Override
    protected @NotNull Component area() {
        return text.text(text.settings().resultsTitleArea());
    }

    /** What {@code /hs search} asks, as the form does. */
    @Override
    public boolean permitted(@NotNull Player player) {
        return AdminSearchMenu.PERMISSION.has(player);
    }

    @Override
    public @NotNull Component subject() {
        return text.text(text.settings().resultsTitleSubject());
    }

    @Override
    protected @NotNull Component emptyLine() {
        return text.text(text.settings().noResultsMiniMessage());
    }

    @Override
    protected @NotNull List<? extends DialogBody> header(@NotNull DialogStyle style) {
        return List.of(MenuDialogs.text(style, text.resultsSummary(type, resolution, results.size())));
    }

    @Override
    protected @NotNull ListRow row(@NotNull Investigation<?, ?> investigation) {
        UUID caseId = investigation.getUniqueIdentifier();
        return ListRow.button(InvestigationRows.label(text.settings().resultRowMiniMessage(), investigation),
                // Pushed onto the trail, so the case's Back returns to these results.
                (player, _) -> CaseScreens.openById(player, plugin, caseId, playerName, this::permitted));
    }

    @Override
    protected @NotNull List<? extends MenuButton> buttonsAbove(@NotNull DialogStyle style) {
        return List.of(MenuDialogs.button(style, ButtonRole.OPEN, text.text(text.settings().newSearchLabel()), null,
                (player, _) -> newSearch(player)));
    }

    private void newSearch(@NotNull Player player) {
        if (MenuNavigator.hasPrevious(player)) {
            // Only the form opens the results on top of something, and it still holds the player.
            MenuNavigator.back(player);
            return;
        }
        MenuNavigator.replace(player, AdminSearchMenu.of(plugin, player, type, resolution, playerName));
    }
}
