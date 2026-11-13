package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.audit;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.audit.AdminSearchMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.audit.AdminSearchResultMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.StatusLine;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.MenuNavigator;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.Opening;
import net.democracycraft.homelandSecurity.internal.util.PlayerTargetResolver;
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
            @NotNull HomelandSecurity plugin,
            @NotNull Player admin,
            @NotNull MenuNavigator.Placement placement,
            @NotNull AdminInvestigationSearch type,
            @NotNull AdminSearchResolution resolution,
            @NotNull String query
    ) {
        MenuNavigator.show(plugin, admin, placement, PlayerTargetResolver.resolve(plugin, query), target -> target == null
                ? Opening.refused(notFound(plugin, query))
                : Opening.screen(AdminSearchResultMenu.of(plugin, admin, type, resolution, target.name(),
                        matches(plugin, type, resolution, target.uniqueIdentifier()))));
    }

    private static @NotNull StatusLine notFound(@NotNull HomelandSecurity plugin, @NotNull String query) {
        AdminSearchMenuConfig text = new AdminSearchMenuConfig(plugin.getAdminSearchMenuConfig(), Map.of());
        return StatusLine.error(text.text(text.settings().playerNotFoundStatus(), Map.of("%player%", query)));
    }

    private static @NotNull List<Investigation<?, ?>> matches(
            @NotNull HomelandSecurity plugin,
            @NotNull AdminInvestigationSearch type,
            @NotNull AdminSearchResolution resolution,
            @NotNull UUID player
    ) {
        return type.find(plugin, player).stream().filter(resolution::matches).toList();
    }
}
