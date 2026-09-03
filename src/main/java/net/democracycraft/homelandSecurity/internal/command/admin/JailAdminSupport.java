package net.democracycraft.homelandSecurity.internal.command.admin;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.jail.JailingManager;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.democracycraft.homelandSecurity.internal.util.PlayerTargetResolver;
import net.democracycraft.homelandSecurity.internal.util.message.MessageKeys;
import net.democracycraft.homelandSecurity.internal.util.message.Messages;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.incendo.cloud.paper.util.sender.Source;
import org.incendo.cloud.permission.Permission;
import org.incendo.cloud.suggestion.SuggestionProvider;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Shared plumbing for the admin jail commands.
 * <p>
 * All three of them do the same three things before they can act: resolve a name that may belong to
 * an offline or never-seen player, hop back to the main thread with the result, and identify the
 * staff member for the audit trail. That is what lives here, so the commands are left with only the
 * part that differs between them.
 */
final class JailAdminSupport {

    /**
     * The admin gate and the jail-specific one together: the old layer checked the parent module's
     * permission before dispatching to the sub-module's own, and both still have to hold.
     */
    static final @NotNull Permission PERMISSION = Permission
            .permission(HomelandSecurityPermission.ADMIN_TOOLS.getPermission())
            .and(Permission.permission(HomelandSecurityPermission.ADMIN_JAIL.getPermission()));

    private JailAdminSupport() {
    }

    /**
     * Resolves a player argument and hands the result to {@code action} on the main thread.
     * <p>
     * The hop is not optional: resolution can finish on a Mojang lookup thread, and everything these
     * commands do next touches Bukkit or fires events.
     *
     * @param plugin the plugin, for the resolver and the scheduler
     * @param sender who to tell when the name resolves to nobody
     * @param input  the name or UUID as typed
     * @param action what to do with the resolved target
     */
    static void withTarget(
            @NotNull HomelandSecurity plugin,
            @NotNull CommandSender sender,
            @NotNull String input,
            @NotNull Consumer<PlayerTargetResolver.ResolvedTarget> action
    ) {
        PlayerTargetResolver.resolve(plugin, input)
                .thenAccept(target -> plugin.getServer().getScheduler().runTask(plugin, () -> {
                    if (target == null) {
                        Messages.send(sender, MessageKeys.COMMON_PLAYER_NOT_FOUND, Messages.value("player", input));
                        return;
                    }
                    action.accept(target);
                }))
                .exceptionally(throwable -> {
                    plugin.getServer().getScheduler().runTask(plugin, () -> Messages.send(sender, MessageKeys.WANTED_RESOLVE_FAILED,
                            Messages.value("player", input),
                            Messages.value("error", throwable.getMessage())));
                    return null;
                });
    }

    /**
     * Identifies the staff member for the audit trail, following the plugin's convention of storing
     * an actor as text rather than a UUID.
     */
    static @NotNull String actorIdentifier(@NotNull CommandSender sender) {
        return sender instanceof Player player ? "player:" + player.getName() : "admin:console";
    }

    /**
     * Gets the jailing manager, or null when the plugin has not finished starting.
     */
    static @Nullable JailingManager jailingManager(@NotNull HomelandSecurity plugin, @NotNull CommandSender sender) {
        try {
            return plugin.getJailingManager();
        } catch (IllegalStateException notReady) {
            Messages.send(sender, MessageKeys.COMMON_JAIL_SYSTEM_LOADING);
            return null;
        }
    }

    /**
     * Suggests online player names, optionally narrowed to those matching a condition.
     * <p>
     * Only online players are suggested even though the commands accept offline ones: the server
     * cannot enumerate every account that ever played, and a suggestion list is a convenience, not
     * the set of valid inputs - which is why the argument stays a plain string parser.
     */
    static @NotNull SuggestionProvider<Source> onlinePlayerSuggestions(@NotNull Predicate<Player> filter) {
        return SuggestionProvider.blockingStrings((context, input) -> {
            String prefix = input.peekString().toLowerCase(Locale.ROOT);
            return Bukkit.getOnlinePlayers().stream()
                    .filter(filter)
                    .map(Player::getName)
                    .filter(name -> name.toLowerCase(Locale.ROOT).startsWith(prefix))
                    .toList();
        });
    }

    /**
     * Suggests the names of online players who are currently serving a sentence.
     */
    static @NotNull SuggestionProvider<Source> jailedPlayerSuggestions(@NotNull HomelandSecurity plugin) {
        return SuggestionProvider.blockingStrings((context, input) -> {
            JailingManager jailingManager;
            try {
                jailingManager = plugin.getJailingManager();
            } catch (IllegalStateException notReady) {
                return List.of(); // tab-completing before startup finished must not throw
            }

            String prefix = input.peekString().toLowerCase(Locale.ROOT);
            return Bukkit.getOnlinePlayers().stream()
                    .filter(player -> jailingManager.isJailed(player.getUniqueId()))
                    .map(Player::getName)
                    .filter(name -> name.toLowerCase(Locale.ROOT).startsWith(prefix))
                    .toList();
        });
    }
}
