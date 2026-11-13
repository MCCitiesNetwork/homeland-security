package net.democracycraft.homelandSecurity.internal.command.admin;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.jail.JailingManager;
import net.democracycraft.homelandSecurity.internal.command.CommandPlayers;
import net.democracycraft.homelandSecurity.internal.command.HomelandSecurityCommandBean;
import net.democracycraft.homelandSecurity.internal.gameplay.record.StaffReasons;
import net.democracycraft.homelandSecurity.internal.util.Actors;
import net.democracycraft.homelandSecurity.internal.util.DurationUtil;
import net.democracycraft.homelandSecurity.internal.util.Failures;
import net.democracycraft.homelandSecurity.internal.util.message.MessageKeys;
import net.democracycraft.homelandSecurity.internal.util.message.Messages;
import org.bukkit.command.CommandSender;
import org.incendo.cloud.Command;
import org.incendo.cloud.context.CommandContext;
import org.incendo.cloud.description.Description;
import org.incendo.cloud.paper.util.sender.Source;
import org.incendo.cloud.parser.standard.DurationParser;
import org.incendo.cloud.parser.standard.EnumParser;
import org.incendo.cloud.parser.standard.StringParser;
import org.jetbrains.annotations.NotNull;

import java.time.Duration;
import java.util.Objects;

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
public record SentenceAdminCommand(@NotNull HomelandSecurity plugin) implements HomelandSecurityCommandBean.Single {

    private static final String PLAYER = "player";
    private static final String ACTION = "action";
    private static final String DURATION = "duration";
    private static final String REASON = "reason";

    public SentenceAdminCommand {
        Objects.requireNonNull(plugin, "plugin");
    }

    @Override
    public @NotNull Command<? extends Source> command(@NotNull Command.Builder<Source> builder) {
        return builder
                .literal("admin")
                .literal("sentence")
                .commandDescription(Description.of("Adds, reduces or sets a player's remaining jail sentence"))
                .permission(JailAdminSupport.PERMISSION)
                // The action is the enum the manager already takes, so the accepted words and the
                // values they map to cannot drift apart the way a hand-written switch let them.
                .required(PLAYER, StringParser.stringParser(), CommandPlayers.prisonerNames(plugin::getJailingManager))
                .required(ACTION, EnumParser.enumParser(JailingManager.SentenceAdjustment.class))
                .required(DURATION, DurationParser.durationParser())
                .optional(REASON, StringParser.greedyStringParser())
                .handler(this::execute)
                .build();
    }

    private void execute(@NotNull CommandContext<Source> context) {
        CommandSender sender = context.sender().source();

        JailingManager jailingManager = JailAdminSupport.jailingManager(plugin, sender);
        if (jailingManager == null) {
            return;
        }

        JailingManager.SentenceAdjustment adjustment = context.get(ACTION);
        long amountMs = context.<Duration>get(DURATION).toMillis();
        String reason = context.<String>optional(REASON).orElse(StaffReasons.SENTENCE_ADJUSTED);
        String actor = Actors.identifier(sender);

        CommandPlayers.withTarget(plugin, sender, context.get(PLAYER), target -> {
            long remainingMs = jailingManager.getRemainingSentenceMs(target.uniqueIdentifier()).orElse(0L);
            if (remainingMs <= 0) {
                Messages.send(sender, MessageKeys.ADMIN_SENT_NOT_SERVING, Messages.value("player", target.name()));
                return;
            }

            jailingManager.adjustSentence(target.uniqueIdentifier(), adjustment, amountMs, actor, reason)
                    // Back to main to read the result: the remaining time advances the sentence row
                    // as it is read, which is a mutation and does not belong on a database thread.
                    .thenRun(() -> plugin.getServer().getScheduler().runTask(plugin, () ->
                            reportOutcome(sender, target.name(), adjustment, amountMs, remainingMs,
                                    jailingManager.getRemainingSentenceMs(target.uniqueIdentifier()).orElse(0L))))
                    .exceptionally(throwable -> {
                        Messages.send(sender, MessageKeys.ADMIN_SENT_ADJUST_FAILED,
                                Messages.value("player", target.name()),
                                Messages.value("error", Failures.messageOf(throwable)));
                        return null;
                    });
        });
    }

    /**
     * Reports what the adjustment did, including the release it may have caused: an admin who
     * reduces a sentence past its end needs to see that the player walked, not just a new total.
     */
    private void reportOutcome(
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
