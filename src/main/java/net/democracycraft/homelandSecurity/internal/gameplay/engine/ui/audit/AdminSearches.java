package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.audit;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.audit.AdminSearchResultMenu;
import net.democracycraft.homelandSecurity.internal.util.PlayerTargetResolver;
import net.democracycraft.homelandSecurity.internal.util.message.MessageKeys;
import net.democracycraft.homelandSecurity.internal.util.message.Messages;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * Runs an admin investigation search: resolves the entered player - name or UUID, offline or
 * through Mojang - then opens the results. The one place the command and the menu both go, so a
 * blank query or an unknown player is answered the same way in both.
 */
public final class AdminSearches {

    private AdminSearches() {
    }

    public static void run(
            @NotNull HomelandSecurity plugin,
            @NotNull Player admin,
            @NotNull AdminInvestigationSearch type,
            @NotNull AdminSearchResolution resolution,
            @NotNull String query
    ) {
        if (query.isBlank()) {
            admin.closeDialog();
            Messages.send(admin, MessageKeys.ADMIN_SEARCH_NO_QUERY);
            return;
        }

        PlayerTargetResolver.resolve(plugin, query).thenAccept(target ->
                plugin.getServer().getScheduler().runTask(plugin, () -> {
                    if (!admin.isOnline()) {
                        return;
                    }
                    if (target == null) {
                        admin.closeDialog();
                        Messages.send(admin, MessageKeys.COMMON_PLAYER_NOT_FOUND, Messages.value("player", query));
                        return;
                    }

                    List<Investigation<?, ?>> results = type.find(plugin, target.uniqueIdentifier())
                            .stream()
                            .filter(resolution::matches)
                            .toList();
                    AdminSearchResultMenu.open(plugin, admin, type, resolution, target.name(), results, 0);
                }));
    }
}
