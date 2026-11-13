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
import org.incendo.cloud.parser.standard.StringParser;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;

/**
 * {@code /hs admin release <player> [reason]} - ends a sentence early as staff.
 * <p>
 * Goes through the ordinary release, so the {@code RELEASE} audit row, the wanted-level reset and
 * the release notification all happen exactly as they would when a sentence runs out. The player is
 * not teleported anywhere - like every other release, they simply walk out.
 * <p>
 * Works on offline players: the sentence lives in the database, not in the session.
 */
public record ReleaseAdminCommand(@NotNull HomelandSecurity plugin) implements HomelandSecurityCommandBean.Single {

    private static final String PLAYER = "player";
    private static final String REASON = "reason";

    public ReleaseAdminCommand {
        Objects.requireNonNull(plugin, "plugin");
    }

    @Override
    public @NotNull Command<? extends Source> command(@NotNull Command.Builder<Source> builder) {
        return builder
                .literal("admin")
                .literal("release")
                .commandDescription(Description.of("Releases a jailed player early, online or offline"))
                .permission(JailAdminSupport.PERMISSION)
                .required(PLAYER, StringParser.stringParser(), CommandPlayers.prisonerNames(plugin::getJailingManager))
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

        String reason = context.<String>optional(REASON).orElse(StaffReasons.RELEASED);
        String actor = Actors.identifier(sender);

        CommandPlayers.withTarget(plugin, sender, context.get(PLAYER), target -> {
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
    }
}
