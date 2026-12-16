package com.minecraftcitiesnetwork.homelandsecurity.investigation.search;

import com.minecraftcitiesnetwork.homelandsecurity.investigation.InvestigationHost;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.Investigation;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.StatusLine;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.MenuNavigator;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.Opening;
import com.minecraftcitiesnetwork.homelandsecurity.profile.PlayerTargetResolver;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Runs an admin investigation search: resolves the entered player - name or UUID, offline or
 * through Mojang - then opens the results. The command and the search form both come here.
 */
public final class AdminSearches {

    private AdminSearches() {
    }

    /**
     * Looks the player up under the loading screen, then opens the cases found where
     * {@code placement} says: on top of the form, or as a root for the command. A name nobody owns
     * is a red line on the form or, from the command, on a screen of its own.
     * Call it on the main thread, with a query that is not blank.
     */
    public static void run(
            @NotNull InvestigationHost plugin,
            @NotNull Player admin,
            @NotNull MenuNavigator.Placement placement,
            @NotNull AdminInvestigationSearch type,
            @NotNull AdminSearchResolution resolution,
            @NotNull String query
    ) {
        MenuNavigator.show(plugin, admin, placement, PlayerTargetResolver.resolve(plugin::accountLookups, plugin::homelandDatabase, query), target ->
                target.map(found -> Opening.screen(AdminSearchResultMenu.of(plugin, admin, type, resolution, found.name(),
                                matches(plugin, type, resolution, found.uniqueIdentifier()))))
                        .orElseGet(() -> Opening.refused(notFound(plugin, query))));
    }

    private static @NotNull StatusLine notFound(@NotNull InvestigationHost plugin, @NotNull String query) {
        AdminSearchMenuConfig text = new AdminSearchMenuConfig(plugin.adminSearchMenuConfig(), Map.of());
        return StatusLine.error(text.text(text.settings().playerNotFoundStatus(), Map.of("%player%", query)));
    }

    private static @NotNull List<Investigation<?, ?>> matches(
            @NotNull InvestigationHost plugin,
            @NotNull AdminInvestigationSearch type,
            @NotNull AdminSearchResolution resolution,
            @NotNull UUID player
    ) {
        return type.find(plugin, player).stream().filter(resolution::matches).toList();
    }
}
