package com.minecraftcitiesnetwork.homelandsecurity.investigation.search;

import com.minecraftcitiesnetwork.homelandsecurity.investigation.InvestigationHost;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.Investigation;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.InvestigationRows;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.DialogStyle;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenText;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.CaseScreens;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.list.ListRow;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.list.ListScreen;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.list.ListView;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.ButtonRole;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.MenuButton;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.MenuDialogs;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.MenuNavigator;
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

    private final @NotNull InvestigationHost plugin;
    private final @NotNull AdminInvestigationSearch type;
    private final @NotNull AdminSearchResolution resolution;
    private final @NotNull String playerName;
    private final @NotNull List<Investigation<?, ?>> results;
    private final @NotNull AdminSearchMenuConfig text;

    private AdminSearchResultMenu(
            @NotNull InvestigationHost plugin,
            @NotNull Player viewer,
            @NotNull AdminInvestigationSearch type,
            @NotNull AdminSearchResolution resolution,
            @NotNull String playerName,
            @NotNull List<Investigation<?, ?>> results,
            @NotNull ListView view
    ) {
        super(plugin::dialogStyle, viewer, view);
        this.plugin = plugin;
        this.type = type;
        this.resolution = resolution;
        this.playerName = playerName;
        this.results = results;
        this.text = new AdminSearchMenuConfig(plugin.adminSearchMenuConfig(), Map.of("%player_name%", playerName));
    }

    /** The results on their first page, for {@code AdminSearches} to open. */
    public static @NotNull AdminSearchResultMenu of(
            @NotNull InvestigationHost plugin,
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
        UUID caseId = investigation.uniqueIdentifier();
        return ListRow.button(InvestigationRows.label(text.settings().resultRowMiniMessage(), investigation),
                // Pushed onto the trail, so the case's Back returns to these results.
                (player, _) -> CaseScreens.openById(player, plugin, caseId, playerName, this::permitted));
    }

    @Override
    protected @NotNull List<? extends MenuButton> buttonsAbove(@NotNull DialogStyle style) {
        return List.of(MenuDialogs.button(style, ButtonRole.OPEN, text.text(text.settings().newSearchLabel()),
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
