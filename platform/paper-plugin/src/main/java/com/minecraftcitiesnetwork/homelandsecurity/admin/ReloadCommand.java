package com.minecraftcitiesnetwork.homelandsecurity.admin;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.context.CommandContext;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import com.minecraftcitiesnetwork.homelandsecurity.api.permission.HomelandSecurityPermission;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandArguments;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandGates;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandRegistration;
import com.minecraftcitiesnetwork.homelandsecurity.config.PluginReload;
import com.minecraftcitiesnetwork.homelandsecurity.config.ReloadFailure;
import com.minecraftcitiesnetwork.homelandsecurity.text.MessageKeys;
import com.minecraftcitiesnetwork.homelandsecurity.text.Messages;
import com.minecraftcitiesnetwork.homelandsecurity.util.StyledLog;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.command.CommandSender;
import org.jetbrains.annotations.NotNull;

/**
 * {@code /hs reload} - re-reads every config and rebuilds the tools from it.
 */
public final class ReloadCommand {

    private ReloadCommand() {
    }

    public static void register(@NotNull CommandRegistration commands, @NotNull AdminHost plugin) {
        commands.hs().then(Commands.literal("reload")
                .requires(CommandGates.anyOf(HomelandSecurityPermission.CORE_RELOAD))
                .executes(context -> execute(plugin, context)));
        commands.help("/hs reload", "Reloads the plugin's configs and tools", HomelandSecurityPermission.CORE_RELOAD);
    }

    private static int execute(@NotNull AdminHost plugin, @NotNull CommandContext<CommandSourceStack> context) {
        CommandSender sender = CommandArguments.sender(context);

        Messages.send(sender, MessageKeys.RELOAD_STARTED);
        PluginReload.run(plugin)
                .thenAccept(outcome -> {
                    if (outcome.toolsReloaded()) {
                        Messages.send(sender, MessageKeys.RELOAD_FINISHED, Messages.value(
                                "clues", String.valueOf(outcome.clues())));
                    } else {
                        Messages.send(sender, MessageKeys.RELOAD_FINISHED_WITHOUT_TOOLS);
                    }
                    Messages.send(sender, MessageKeys.RELOAD_JAIL_HISTORY_LOADED);
                    outcome.scannersReloaded()
                            .thenRun(() -> Messages.send(sender, MessageKeys.RELOAD_SCANNER_LOCATIONS_LOADED));
                })
                .exceptionally(throwable -> {
                    // Off the main thread when a config file failed, and the sender hears it there.
                    plugin.plugin().getServer().getScheduler().runTask(plugin.plugin(), () -> tellFailure(plugin, sender, throwable));
                    return null;
                });
        return Command.SINGLE_SUCCESS;
    }

    private static void tellFailure(@NotNull AdminHost plugin, @NotNull CommandSender sender, @NotNull Throwable throwable) {
        if (!ReloadFailure.isConfigFailure(throwable)) {
            // A config failure was logged file by file as it was found.
            StyledLog.error(plugin.plugin().getLogger(), "Reload", "An error occurred while reloading the config.", throwable);
        }
        for (ReloadFailure.Reply reply : ReloadFailure.replies(throwable)) {
            TagResolver[] values = reply.values().entrySet().stream()
                    .map(value -> Messages.value(value.getKey(), value.getValue()))
                    .toArray(TagResolver[]::new);
            Messages.send(sender, reply.key(), values);
        }
    }
}
