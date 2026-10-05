package net.democracycraft.homelandSecurity.internal.command;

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
import org.incendo.cloud.suggestion.SuggestionProvider;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * What commands that deal in players share: who is running the command, which online player a name
 * means, and whose names to suggest.
 * <p>
 * Only online players are ever suggested, even where a command accepts offline ones: the server
 * cannot enumerate every account that ever played, and a suggestion list is a convenience, not the
 * set of valid inputs - which is why those arguments stay plain string parsers.
 */
public final class CommandPlayers {

    private CommandPlayers() {
    }

    /** Every online player's name. */
    public static @NotNull SuggestionProvider<Source> onlineNames() {
        return names(_ -> true, _ -> true);
    }

    /**
     * Online names, offered only to a sender who holds this permission: a completion list is a
     * disclosure like any other.
     */
    public static @NotNull SuggestionProvider<Source> onlineNamesFor(@NotNull HomelandSecurityPermission permission) {
        return names(permission::has, _ -> true);
    }

    /** The names of online players serving a sentence. */
    public static @NotNull SuggestionProvider<Source> prisonerNames(@NotNull Supplier<JailingManager> jailingManager) {
        return prisonerNamesFor(_ -> true, jailingManager);
    }

    /**
     * The names of online players serving a sentence, offered only to a sender this allows. Nobody is
     * serving one while the jail system is still starting: tab-completing before startup finished
     * must not throw.
     */
    public static @NotNull SuggestionProvider<Source> prisonerNamesFor(
            @NotNull Predicate<CommandSender> offeredTo,
            @NotNull Supplier<JailingManager> jailingManager) {
        return names(offeredTo, player -> {
            try {
                return jailingManager.get().isJailed(player.getUniqueId());
            } catch (IllegalStateException notReady) {
                return false;
            }
        });
    }

    /**
     * The sender as a player. Any other sender is told why not, and gets null.
     *
     * @param playersOnlyKey the message saying why this needs a player
     */
    public static @Nullable Player playerOrTell(@NotNull CommandSender sender, @NotNull String playersOnlyKey) {
        if (sender instanceof Player player) {
            return player;
        }
        Messages.send(sender, playersOnlyKey);
        return null;
    }

    /**
     * The online player with exactly this name. When there is none, the sender asking is told, and
     * gets null.
     *
     * @param offlineKey the message saying that player isn't online, given the name as {@code <player>}
     */
    public static @Nullable Player onlineOrTell(@NotNull CommandSender asking, @NotNull String name, @NotNull String offlineKey) {
        Player target = Bukkit.getPlayerExact(name);
        if (target == null) {
            Messages.send(asking, offlineKey, Messages.value("player", name));
        }
        return target;
    }

    /**
     * @param offeredTo whether this sender is offered any names at all
     * @param which     which online players' names to offer; asked only of names that match what has
     *                  been typed so far
     */
    private static @NotNull SuggestionProvider<Source> names(
            @NotNull Predicate<CommandSender> offeredTo,
            @NotNull Predicate<Player> which) {
        return SuggestionProvider.blockingStrings((context, input) -> {
            if (!offeredTo.test(context.sender().source())) {
                return List.of();
            }
            String prefix = input.peekString().toLowerCase(Locale.ROOT);
            return Bukkit.getOnlinePlayers().stream()
                    .filter(player -> player.getName().toLowerCase(Locale.ROOT).startsWith(prefix))
                    .filter(which)
                    .map(Player::getName)
                    .toList();
        });
    }

    /**
     * Resolves a player argument - online, offline or never seen here - and hands the result to
     * {@code action} on the main thread.
     * <p>
     * The hop is not optional: resolution can finish on a Mojang lookup thread, and what a command
     * does next touches Bukkit or fires events.
     *
     * @param plugin the plugin, for the resolver and the scheduler
     * @param sender who to tell when the name resolves to nobody, or the lookup fails
     * @param input  the name or UUID as typed
     * @param action what to do with the resolved target
     */
    public static void withTarget(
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
}
