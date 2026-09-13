package net.democracycraft.homelandSecurity.internal.command.admin;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.democracycraft.homelandSecurity.internal.command.HomelandSecurityCommandBean;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.intent.ShotIntentPipeline;
import net.democracycraft.homelandSecurity.internal.util.message.MessageKeys;
import net.democracycraft.homelandSecurity.internal.util.message.Messages;
import org.bukkit.command.CommandSender;
import org.incendo.cloud.Command;
import org.incendo.cloud.context.CommandContext;
import org.incendo.cloud.description.Description;
import org.incendo.cloud.paper.util.sender.Source;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;

/**
 * {@code /hs admin shots} - the counters behind missed-shot judging.
 * <p>
 * A dropped shot is silent by design, so this is how a report of 'misses are not being
 * recorded' gets checked against the queue-full and tick-cap counts before anyone reads code.
 */
public record ShotsAdminCommand(@NotNull HomelandSecurity plugin) implements HomelandSecurityCommandBean.Single {

    public ShotsAdminCommand {
        Objects.requireNonNull(plugin, "plugin");
    }

    @Override
    public @NotNull Command<? extends Source> command(@NotNull Command.Builder<Source> builder) {
        return builder
                .literal("admin")
                .literal("shots")
                .commandDescription(Description.of("Shows the counters behind missed-shot judging"))
                .permission(HomelandSecurityPermission.ADMIN_TOOLS.getPermission())
                .handler(this::execute)
                .build();
    }

    private void execute(@NotNull CommandContext<Source> context) {
        CommandSender sender = context.sender().source();
        ShotIntentPipeline pipeline = plugin.getShotIntentPipeline();

        Messages.send(sender, MessageKeys.ADMIN_SHOTS_HEADER);
        Messages.send(sender, MessageKeys.ADMIN_SHOTS_FIREARMS, Messages.value("plugin", plugin.getFirearmIntegration().pluginName()));
        Messages.send(sender, MessageKeys.ADMIN_SHOTS_JUDGED, Messages.value("count", String.valueOf(pipeline.evaluated())));
        Messages.send(sender, MessageKeys.ADMIN_SHOTS_DROPPED,
                Messages.value("cooldown", String.valueOf(pipeline.droppedCooldown())),
                Messages.value("cap", String.valueOf(pipeline.droppedTickCap())),
                Messages.value("queue", String.valueOf(pipeline.droppedQueueFull())));
        Messages.send(sender, MessageKeys.ADMIN_SHOTS_IN_FLIGHT,
                Messages.value("queued", String.valueOf(pipeline.queued())),
                Messages.value("guns", String.valueOf(plugin.getFirearmIntegration().shotsInFlight())),
                Messages.value("hits", String.valueOf(plugin.getPendingWeaponHits().size())));
    }
}
