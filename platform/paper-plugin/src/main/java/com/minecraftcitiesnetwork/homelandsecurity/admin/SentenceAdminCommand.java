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
import com.minecraftcitiesnetwork.homelandsecurity.jail.SentenceArithmetic;
import com.minecraftcitiesnetwork.homelandsecurity.record.StaffReasons;
import com.minecraftcitiesnetwork.homelandsecurity.util.Actors;
import com.minecraftcitiesnetwork.homelandsecurity.util.DurationUtil;
import com.minecraftcitiesnetwork.homelandsecurity.util.Failures;
import com.minecraftcitiesnetwork.homelandsecurity.text.MessageKeys;
import com.minecraftcitiesnetwork.homelandsecurity.text.Messages;
import org.bukkit.command.CommandSender;
import org.jetbrains.annotations.NotNull;

import java.time.Duration;
import java.util.Optional;

/**
 * {@code /hs admin sentence <player> <add|reduce|set> <duration> [reason]} - rewrites an outstanding
 * sentence as staff.
 * <p>
 * Only ever edits a sentence that already exists - there is no way to sentence somebody who was
 * never jailed, because a sentence without a jail has no region to serve it in and no arrest behind
 * it. Use {@code /hs admin jail} for that.
 * <p>
 * Works on offline players: the sentence lives in the database, not in the session. Reducing or
 * setting a sentence down to nothing releases the player through the normal release flow, credited
 * to the staff member who ran the command.
 */
public final class SentenceAdminCommand {

    private static final @NotNull String PLAYER = "player";
    private static final @NotNull String ACTION = "action";
    private static final @NotNull String DURATION = "duration";
    private static final @NotNull String REASON = "reason";

    private SentenceAdminCommand() {
    }

    public static void register(@NotNull CommandRegistration commands, @NotNull AdminHost plugin) {
        Command<CommandSourceStack> sentence = context -> execute(plugin, context);
        commands.admin().then(Commands.literal("sentence")
                .requires(JailAdminSupport.GATE)
                .then(Commands.argument(PLAYER, StringArgumentType.word())
                        .suggests(CommandPlayers.prisonerNames(plugin::jailingManager))
                        // The action is the enum the manager already takes, so the accepted words and the
                        // values they map to cannot drift apart the way a hand-written switch let them.
                        .then(CommandArguments.enumNode(ACTION, JailingManager.SentenceAdjustment.class)
                                .then(Commands.argument(DURATION, StringArgumentType.word())
                                        .executes(sentence)
                                        .then(Commands.argument(REASON, StringArgumentType.greedyString())
                                                .executes(sentence))))));
        commands.helpAllOf("/hs admin sentence <player> <action> <duration> [reason]",
                "Adds, reduces or sets a player's remaining jail sentence", JailAdminSupport.PERMISSIONS);
    }

    private static int execute(@NotNull AdminHost plugin, @NotNull CommandContext<CommandSourceStack> context) {
        CommandSender sender = CommandArguments.sender(context);

        Optional<JailingManager> readyManager = JailAdminSupport.jailingManager(plugin, sender);
        if (readyManager.isEmpty()) {
            return Command.SINGLE_SUCCESS;
        }
        JailingManager jailingManager = readyManager.orElseThrow();

        Optional<JailingManager.SentenceAdjustment> chosen =
                CommandArguments.enumOrTell(context, ACTION, JailingManager.SentenceAdjustment.class);
        if (chosen.isEmpty()) {
            return Command.SINGLE_SUCCESS;
        }
        Optional<Duration> length = CommandArguments.durationOrTell(context, DURATION);
        if (length.isEmpty()) {
            return Command.SINGLE_SUCCESS;
        }
        JailingManager.SentenceAdjustment adjustment = chosen.get();
        long amountMs = length.get().toMillis();
        String reason = CommandArguments.optionalString(context, REASON).orElse(StaffReasons.SENTENCE_ADJUSTED);
        String actor = Actors.identifier(sender);

        CommandPlayers.withTarget(plugin, sender, CommandArguments.string(context, PLAYER), target -> {
            long remainingMs = jailingManager.getRemainingSentenceMs(target.uniqueIdentifier()).orElse(0L);
            if (remainingMs <= 0) {
                Messages.send(sender, MessageKeys.ADMIN_SENT_NOT_SERVING, Messages.value("player", target.name()));
                return;
            }

            // Worked out from the same reading as "from", on the same tick the jail applies it, so
            // the line's two times differ by exactly the amount. Read again a tick later, the
            // clock had moved and both ends rounded to whole seconds apart.
            long updatedMs = SentenceArithmetic.appliedTo(adjustment, remainingMs, amountMs);
            jailingManager.adjustSentence(target.uniqueIdentifier(), adjustment, amountMs, actor, reason)
                    .thenRun(() -> plugin.plugin().getServer().getScheduler().runTask(plugin.plugin(), () ->
                            reportOutcome(sender, target.name(), adjustment, amountMs, remainingMs, updatedMs)))
                    .exceptionally(throwable -> {
                        Messages.send(sender, MessageKeys.ADMIN_SENT_ADJUST_FAILED,
                                Messages.value("player", target.name()),
                                Messages.value("error", Failures.messageOf(throwable)));
                        return null;
                    });
        });
        return Command.SINGLE_SUCCESS;
    }

    /**
     * Reports what the adjustment did, including the release it may have caused: an admin who
     * reduces a sentence past its end needs to see that the player walked, not just a new total.
     */
    private static void reportOutcome(
            @NotNull CommandSender sender,
            @NotNull String targetName,
            @NotNull JailingManager.SentenceAdjustment adjustment,
            long amountMs,
            long previousMs,
            long currentMs
    ) {
        String change = switch (adjustment) {
            case ADD -> "Added " + DurationUtil.format(amountMs) + " to";
            case REDUCE -> "Took " + DurationUtil.format(amountMs) + " off";
            case SET -> "Set";
        };

        Messages.send(sender, MessageKeys.ADMIN_SENT_ADJUSTED,
                Messages.value("change", change),
                Messages.value("player", targetName),
                Messages.value("from", DurationUtil.format(previousMs)),
                Messages.value("to", DurationUtil.format(currentMs)));

        if (currentMs <= 0) {
            Messages.send(sender, MessageKeys.ADMIN_SENT_ENDED, Messages.value("player", targetName));
        }
    }
}
