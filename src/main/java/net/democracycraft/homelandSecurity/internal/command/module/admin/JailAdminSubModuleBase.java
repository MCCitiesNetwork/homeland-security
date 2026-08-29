package net.democracycraft.homelandSecurity.internal.command.module.admin;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.jail.JailingManager;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.democracycraft.homelandSecurity.internal.command.module.SubModule;
import net.democracycraft.homelandSecurity.internal.util.PlayerTargetResolver;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Shared plumbing for the admin jail sub-commands.
 * <p>
 * All three of them do the same three things before they can act: resolve a name that may belong to
 * an offline or never-seen player, hop back to the main thread with the result, and identify the
 * staff member for the audit trail. That is what lives here, so the sub-commands are left with only
 * the part that differs between them.
 */
abstract class JailAdminSubModuleBase implements SubModule {

    protected final @NotNull HomelandSecurity plugin;

    protected JailAdminSubModuleBase(@NotNull HomelandSecurity plugin) {
        this.plugin = plugin;
    }

    @Override
    public @NotNull String getPermission() {
        return HomelandSecurityPermission.ADMIN_JAIL.getPermission();
    }

    /**
     * Resolves a player argument and hands the result to {@code action} on the main thread.
     * <p>
     * The hop is not optional: resolution can finish on a Mojang lookup thread, and everything these
     * commands do next touches Bukkit or fires events.
     *
     * @param sender who to tell when the name resolves to nobody
     * @param input  the name or UUID as typed
     * @param action what to do with the resolved target
     */
    protected void withTarget(
            @NotNull CommandSender sender,
            @NotNull String input,
            @NotNull Consumer<PlayerTargetResolver.ResolvedTarget> action
    ) {
        PlayerTargetResolver.resolve(plugin, input)
                .thenAccept(target -> plugin.getServer().getScheduler().runTask(plugin, () -> {
                    if (target == null) {
                        sender.sendMessage(Component.text("Player not found: " + input, NamedTextColor.RED));
                        return;
                    }
                    action.accept(target);
                }))
                .exceptionally(throwable -> {
                    plugin.getServer().getScheduler().runTask(plugin, () -> sender.sendMessage(
                            Component.text("Failed to resolve " + input + ": " + throwable.getMessage(), NamedTextColor.RED)));
                    return null;
                });
    }

    /**
     * Identifies the staff member for the audit trail, following the plugin's convention of storing
     * an actor as text rather than a UUID.
     */
    protected @NotNull String actorIdentifier(@NotNull CommandSender sender) {
        return sender instanceof Player player ? "player:" + player.getName() : "admin:console";
    }

    /**
     * Gets the jailing manager, or null when the plugin has not finished starting.
     */
    protected JailingManager jailingManager(@NotNull CommandSender sender) {
        try {
            return plugin.getJailingManager();
        } catch (IllegalStateException notReady) {
            sender.sendMessage(Component.text("The jail system is still loading. Please try again in a moment.", NamedTextColor.YELLOW));
            return null;
        }
    }

    /**
     * Completes online player names, optionally narrowed to those matching a condition.
     * <p>
     * Only online players are suggested even though the commands accept offline ones: the server
     * cannot enumerate every account that ever played, and a suggestion list is a convenience, not
     * the set of valid inputs.
     */
    protected @NotNull List<String> completeOnlinePlayers(@NotNull String partial, @NotNull Predicate<Player> filter) {
        String prefix = partial.toLowerCase(Locale.ROOT);
        return Bukkit.getOnlinePlayers().stream()
                .filter(filter)
                .map(Player::getName)
                .filter(name -> name.toLowerCase(Locale.ROOT).startsWith(prefix))
                .toList();
    }

    /**
     * Completes the names of online players who are currently serving a sentence.
     */
    protected @NotNull List<String> completeJailedPlayers(@NotNull String partial) {
        JailingManager jailingManager;
        try {
            jailingManager = plugin.getJailingManager();
        } catch (IllegalStateException notReady) {
            return List.of(); // tab-completing before startup finished must not throw
        }
        return completeOnlinePlayers(partial, player -> jailingManager.isJailed(player.getUniqueId()));
    }
}
