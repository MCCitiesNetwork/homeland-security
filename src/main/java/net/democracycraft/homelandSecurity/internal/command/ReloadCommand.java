package net.democracycraft.homelandSecurity.internal.command;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.democracycraft.homelandSecurity.internal.data.config.PluginReload;
import net.democracycraft.homelandSecurity.internal.util.StyledLog;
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
 * {@code /hs reload} - re-reads every config and rebuilds the tools from it.
 */
public record ReloadCommand(@NotNull HomelandSecurity plugin) implements HomelandSecurityCommandBean.Single {

    public ReloadCommand {
        Objects.requireNonNull(plugin, "plugin");
    }

    @Override
    public @NotNull Command<? extends Source> command(@NotNull Command.Builder<Source> builder) {
        return builder
                .literal("reload")
                .commandDescription(Description.of("Reloads the plugin's configs and tools"))
                .permission(HomelandSecurityPermission.CORE_RELOAD.getPermission())
                .handler(this::execute)
                .build();
    }

    private void execute(@NotNull CommandContext<Source> context) {
        CommandSender sender = context.sender().source();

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
                    StyledLog.error(plugin.getComponentLogger(), "Reload",
                            "An error occurred while reloading the config.", throwable);
                    Messages.send(sender, MessageKeys.RELOAD_FAILED);
                    return null;
                });
    }
}
