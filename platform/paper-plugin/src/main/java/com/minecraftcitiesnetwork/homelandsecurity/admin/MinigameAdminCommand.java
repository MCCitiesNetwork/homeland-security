package com.minecraftcitiesnetwork.homelandsecurity.admin;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import com.minecraftcitiesnetwork.homelandsecurity.api.minigame.Minigame;
import com.minecraftcitiesnetwork.homelandsecurity.api.minigame.MinigameState;
import com.minecraftcitiesnetwork.homelandsecurity.api.permission.HomelandSecurityPermission;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandArguments;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandGates;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandPlayers;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandRegistration;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandSuggestions;
import com.minecraftcitiesnetwork.homelandsecurity.util.DurationUtil;
import com.minecraftcitiesnetwork.homelandsecurity.text.MessageKeys;
import com.minecraftcitiesnetwork.homelandsecurity.text.Messages;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * {@code /hs admin minigame ...} - reaches into a minigame someone is mid-way through: pause it,
 * resume it, cancel it, force it to end either way, or list what is running.
 * <p>
 * {@code pause}, {@code resume} and {@code cancel} take {@code all} as well as a player, because
 * they are the three that make sense server-wide; {@code win} and {@code lose} decide one player's
 * session and never took it. That split was a string compare in the old completion code and a
 * second one in the handler - here each verb is its own node, so the argument that completes is the
 * argument that runs.
 */
public final class MinigameAdminCommand {

    private static final @NotNull String ALL = "all";
    private static final @NotNull String TARGET = "target";

    private MinigameAdminCommand() {
    }

    public static void register(@NotNull CommandRegistration commands, @NotNull AdminHost plugin) {
        commands.admin()
                .then(Commands.literal("minigame")
                        .requires(CommandGates.anyOf(HomelandSecurityPermission.ADMIN_TOOLS))
                        .then(targeted(plugin, "pause", true, MinigameAdminCommand::pause))
                        .then(targeted(plugin, "resume", true, MinigameAdminCommand::resume))
                        .then(targeted(plugin, "cancel", true, MinigameAdminCommand::cancel))
                        .then(targeted(plugin, "win", false, MinigameAdminCommand::win))
                        .then(targeted(plugin, "lose", false, MinigameAdminCommand::lose))
                        .then(Commands.literal("list")
                                .executes(context -> executeList(plugin, context))));

        commands.help("/hs admin minigame pause <target>", "Pauses a running minigame, or every one of them",
                HomelandSecurityPermission.ADMIN_TOOLS);
        commands.help("/hs admin minigame resume <target>", "Resumes a paused minigame, or every one of them",
                HomelandSecurityPermission.ADMIN_TOOLS);
        commands.help("/hs admin minigame cancel <target>", "Cancels a minigame, or every one of them",
                HomelandSecurityPermission.ADMIN_TOOLS);
        commands.help("/hs admin minigame win <target>", "Ends a player's minigame as a win",
                HomelandSecurityPermission.ADMIN_TOOLS);
        commands.help("/hs admin minigame lose <target>", "Ends a player's minigame as a loss",
                HomelandSecurityPermission.ADMIN_TOOLS);
        commands.help("/hs admin minigame list", "Lists every active minigame", HomelandSecurityPermission.ADMIN_TOOLS);
    }

    /** What a verb does with the target the sender typed. */
    private interface Verb {
        int run(@NotNull AdminHost plugin, @NotNull CommandContext<CommandSourceStack> context);
    }

    private static int pause(@NotNull AdminHost plugin, @NotNull CommandContext<CommandSourceStack> context) {
        CommandSender sender = CommandArguments.sender(context);
        String target = CommandArguments.string(context, TARGET);

        if (target.equalsIgnoreCase(ALL)) {
            plugin.minigameManager().pauseAll();
            Messages.send(sender, MessageKeys.ADMIN_MG_ALL_PAUSED);
            return Command.SINGLE_SUCCESS;
        }

        resolveAndExecute(plugin, sender, target, minigame -> {
            if (minigame.state() != MinigameState.RUNNING) {
                Messages.send(sender, MessageKeys.ADMIN_MG_NOT_RUNNING);
                return;
            }
            minigame.pause();
            Messages.send(sender, MessageKeys.ADMIN_MG_PAUSED_FOR,
                    Messages.value("player", minigame.player().getName()));
        });
        return Command.SINGLE_SUCCESS;
    }

    private static int resume(@NotNull AdminHost plugin, @NotNull CommandContext<CommandSourceStack> context) {
        CommandSender sender = CommandArguments.sender(context);
        String target = CommandArguments.string(context, TARGET);

        if (target.equalsIgnoreCase(ALL)) {
            plugin.minigameManager().resumeAll();
            Messages.send(sender, MessageKeys.ADMIN_MG_ALL_RESUMED);
            return Command.SINGLE_SUCCESS;
        }

        resolveAndExecute(plugin, sender, target, minigame -> {
            if (minigame.state() != MinigameState.PAUSED) {
                Messages.send(sender, MessageKeys.ADMIN_MG_NOT_PAUSED);
                return;
            }
            minigame.resume();
            Messages.send(sender, MessageKeys.ADMIN_MG_RESUMED_FOR,
                    Messages.value("player", minigame.player().getName()));
        });
        return Command.SINGLE_SUCCESS;
    }

    private static int cancel(@NotNull AdminHost plugin, @NotNull CommandContext<CommandSourceStack> context) {
        CommandSender sender = CommandArguments.sender(context);
        String target = CommandArguments.string(context, TARGET);

        if (target.equalsIgnoreCase(ALL)) {
            plugin.minigameManager().cancelAll();
            Messages.send(sender, MessageKeys.ADMIN_MG_ALL_CANCELLED);
            return Command.SINGLE_SUCCESS;
        }

        resolveAndExecute(plugin, sender, target, minigame -> {
            minigame.cancel();
            Messages.send(sender, MessageKeys.ADMIN_MG_CANCELLED_FOR,
                    Messages.value("player", minigame.player().getName()));
        });
        return Command.SINGLE_SUCCESS;
    }

    private static int win(@NotNull AdminHost plugin, @NotNull CommandContext<CommandSourceStack> context) {
        CommandSender sender = CommandArguments.sender(context);
        resolveAndExecute(plugin, sender, CommandArguments.string(context, TARGET), minigame -> {
            minigame.forceWin();
            Messages.send(sender, MessageKeys.ADMIN_MG_FORCE_WON_FOR,
                    Messages.value("player", minigame.player().getName()));
        });
        return Command.SINGLE_SUCCESS;
    }

    private static int lose(@NotNull AdminHost plugin, @NotNull CommandContext<CommandSourceStack> context) {
        CommandSender sender = CommandArguments.sender(context);
        resolveAndExecute(plugin, sender, CommandArguments.string(context, TARGET), minigame -> {
            minigame.forceLoss();
            Messages.send(sender, MessageKeys.ADMIN_MG_FORCE_LOST_FOR,
                    Messages.value("player", minigame.player().getName()));
        });
        return Command.SINGLE_SUCCESS;
    }

    private static int executeList(@NotNull AdminHost plugin, @NotNull CommandContext<CommandSourceStack> context) {
        CommandSender sender = CommandArguments.sender(context);
        List<Minigame> minigames = SeenMinigames.by(sender, plugin);

        if (minigames.isEmpty()) {
            Messages.send(sender, MessageKeys.ADMIN_MG_NONE_ACTIVE);
            return Command.SINGLE_SUCCESS;
        }

        Messages.send(sender, MessageKeys.ADMIN_MG_LIST_HEADER);
        for (Minigame minigame : minigames) {
            String playerName = minigame.player().getName();
            String state = minigame.state().name();
            int remaining = minigame.remainingTimeSeconds();
            String time = DurationUtil.clock(remaining);

            Messages.send(sender, MessageKeys.ADMIN_MG_LIST_ENTRY,
                    Messages.value("player", playerName),
                    Messages.value("state", state),
                    Messages.value("time", time));
        }

        Messages.send(sender, MessageKeys.ADMIN_MG_LIST_TOTAL, Messages.value("total", String.valueOf(minigames.size())));
        return Command.SINGLE_SUCCESS;
    }

    // Helpers

    /**
     * A verb and the player it acts on. The target stays a plain word because {@code all} is not a
     * player at all, and a name that is not online is answered as having no minigame.
     */
    private static @NotNull LiteralArgumentBuilder<CommandSourceStack> targeted(
            @NotNull AdminHost plugin,
            @NotNull String verb,
            boolean acceptsAll,
            @NotNull Verb handler) {
        return Commands.literal(verb)
                .then(Commands.argument(TARGET, StringArgumentType.word())
                        .suggests(minigameTargets(plugin, acceptsAll))
                        .executes(context -> handler.run(plugin, context)));
    }

    private static @NotNull SuggestionProvider<CommandSourceStack> minigameTargets(
            @NotNull AdminHost plugin, boolean acceptsAll) {
        return CommandSuggestions.of((sender, partial) -> {
            List<String> options = new ArrayList<>();
            if (acceptsAll && ALL.startsWith(partial)) {
                options.add(ALL);
            }
            // Only a live session can be acted on, so only its player is worth offering. The manager
            // is built in onLoad, before any command exists, so it is always there to ask.
            for (Minigame minigame : plugin.minigameManager().allMinigames()) {
                if (minigame.state() != MinigameState.RUNNING && minigame.state() != MinigameState.PAUSED) {
                    continue;
                }
                String name = minigame.player().getName();
                if (name.toLowerCase(Locale.ROOT).startsWith(partial)) {
                    options.add(name);
                }
            }
            return options;
        });
    }

    /**
     * Runs {@code action} on the minigame of the online player named {@code target}. A minigame belongs
     * to a player who is on the server, so a name that is not online is answered as having none, on the
     * main thread, with no lookup.
     */
    private static void resolveAndExecute(
            @NotNull AdminHost plugin,
            @NotNull CommandSender sender,
            @NotNull String target,
            @NotNull Consumer<Minigame> action) {
        Optional<Player> named = CommandPlayers.onlineOrTell(sender, target, MessageKeys.ADMIN_MG_NONE_FOR_PLAYER);
        if (named.isEmpty()) {
            return;
        }
        Player player = named.get();
        Optional<Minigame> minigame = plugin.minigameManager().getMinigameByPlayer(player);
        if (minigame.isEmpty()) {
            Messages.send(sender, MessageKeys.ADMIN_MG_NONE_FOR_PLAYER, Messages.value("player", player.getName()));
            return;
        }
        action.accept(minigame.orElseThrow());
    }
}
