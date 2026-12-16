package com.minecraftcitiesnetwork.homelandsecurity.admin;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.context.CommandContext;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandArguments;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandGates;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandRegistration;
import com.minecraftcitiesnetwork.homelandsecurity.api.permission.HomelandSecurityPermission;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.intent.ShotIntentPipeline;
import com.minecraftcitiesnetwork.homelandsecurity.text.MessageKeys;
import com.minecraftcitiesnetwork.homelandsecurity.text.Messages;
import org.bukkit.command.CommandSender;
import org.jetbrains.annotations.NotNull;


/**
 * {@code /hs admin shots} - the counters behind missed-shot judging.
 * <p>
 * A dropped shot is silent by design, so this is how a report of 'misses are not being
 * recorded' gets checked against the queue-full and tick-cap counts before anyone reads code.
 */
public final class ShotsAdminCommand {

    private ShotsAdminCommand() {
    }

    public static void register(@NotNull CommandRegistration commands, @NotNull AdminHost plugin) {
        commands.admin().then(Commands.literal("shots")
                .requires(CommandGates.anyOf(HomelandSecurityPermission.ADMIN_TOOLS))
                .executes(context -> execute(plugin, context)));
        commands.help("/hs admin shots", "Shows the counters behind missed-shot judging", HomelandSecurityPermission.ADMIN_TOOLS);
    }

    private static int execute(@NotNull AdminHost plugin, @NotNull CommandContext<CommandSourceStack> context) {
        CommandSender sender = CommandArguments.sender(context);
        ShotIntentPipeline pipeline = plugin.shotIntentPipeline();

        Messages.send(sender, MessageKeys.ADMIN_SHOTS_HEADER);
        Messages.send(sender, MessageKeys.ADMIN_SHOTS_FIREARMS, Messages.value("plugin", plugin.firearmIntegration().pluginName()));
        Messages.send(sender, MessageKeys.ADMIN_SHOTS_JUDGED, Messages.value("count", String.valueOf(pipeline.evaluated())));
        Messages.send(sender, MessageKeys.ADMIN_SHOTS_DROPPED,
                Messages.value("cooldown", String.valueOf(pipeline.droppedCooldown())),
                Messages.value("cap", String.valueOf(pipeline.droppedTickCap())),
                Messages.value("queue", String.valueOf(pipeline.droppedQueueFull())));
        Messages.send(sender, MessageKeys.ADMIN_SHOTS_IN_FLIGHT,
                Messages.value("queued", String.valueOf(pipeline.queued())),
                Messages.value("guns", String.valueOf(plugin.firearmIntegration().shotsInFlight())),
                Messages.value("hits", String.valueOf(plugin.pendingWeaponHits().size())));
        return Command.SINGLE_SUCCESS;
    }
}
