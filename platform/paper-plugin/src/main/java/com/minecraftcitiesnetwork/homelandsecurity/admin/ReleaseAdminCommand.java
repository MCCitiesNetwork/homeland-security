package com.minecraftcitiesnetwork.homelandsecurity.admin;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandArguments;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandRegistration;
import com.minecraftcitiesnetwork.homelandsecurity.api.jail.JailingManager;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandPlayers;
import com.minecraftcitiesnetwork.homelandsecurity.record.StaffReasons;
import com.minecraftcitiesnetwork.homelandsecurity.util.Actors;
import com.minecraftcitiesnetwork.homelandsecurity.util.DurationUtil;
import com.minecraftcitiesnetwork.homelandsecurity.util.Failures;
import com.minecraftcitiesnetwork.homelandsecurity.text.MessageKeys;
import com.minecraftcitiesnetwork.homelandsecurity.text.Messages;
import org.bukkit.command.CommandSender;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;

/**
 * {@code /hs admin release <player> [reason]} - ends a sentence early as staff.
 * <p>
 * Goes through the ordinary release, so the {@code RELEASE} audit row, the wanted-level reset and
 * the release notification all happen exactly as they would when a sentence runs out. The player is
 * not teleported anywhere - like every other release, they simply walk out.
 * <p>
 * Works on offline players: the sentence lives in the database, not in the session.
 */
public final class ReleaseAdminCommand {

    private static final @NotNull String PLAYER = "player";
    private static final @NotNull String REASON = "reason";

    private ReleaseAdminCommand() {
    }

    public static void register(@NotNull CommandRegistration commands, @NotNull AdminHost plugin) {
        Command<CommandSourceStack> release = context -> execute(plugin, context);
        commands.admin().then(Commands.literal("release")
                .requires(JailAdminSupport.GATE)
                .then(Commands.argument(PLAYER, StringArgumentType.word())
                        .suggests(CommandPlayers.prisonerNames(plugin::jailingManager))
                        .executes(release)
                        .then(Commands.argument(REASON, StringArgumentType.greedyString())
                                .executes(release))));
        commands.helpAllOf("/hs admin release <player> [reason]", "Releases a jailed player early, online or offline",
                JailAdminSupport.PERMISSIONS);
    }

    private static int execute(@NotNull AdminHost plugin, @NotNull CommandContext<CommandSourceStack> context) {
        CommandSender sender = CommandArguments.sender(context);

        Optional<JailingManager> readyManager = JailAdminSupport.jailingManager(plugin, sender);
        if (readyManager.isEmpty()) {
            return Command.SINGLE_SUCCESS;
        }
        JailingManager jailingManager = readyManager.orElseThrow();

        String reason = CommandArguments.optionalString(context, REASON).orElse(StaffReasons.RELEASED);
        String actor = Actors.identifier(sender);

        CommandPlayers.withTarget(plugin, sender, CommandArguments.string(context, PLAYER), target -> {
            long remainingMs = jailingManager.getRemainingSentenceMs(target.uniqueIdentifier()).orElse(0L);
            if (remainingMs <= 0) {
                Messages.send(sender, MessageKeys.ADMIN_RELEASE_NOT_SERVING, Messages.value("player", target.name()));
                return;
            }

            jailingManager.releaseSentence(target.uniqueIdentifier(), actor, reason)
                    .thenRun(() -> Messages.send(sender, MessageKeys.ADMIN_RELEASE_RELEASED,
                            Messages.value("player", target.name()),
                            Messages.value("remaining", DurationUtil.format(remainingMs))))
                    .exceptionally(throwable -> {
                        Messages.send(sender, MessageKeys.ADMIN_RELEASE_FAILED,
                                Messages.value("player", target.name()),
                                Messages.value("error", Failures.messageOf(throwable)));
                        return null;
                    });
        });
        return Command.SINGLE_SUCCESS;
    }
}
