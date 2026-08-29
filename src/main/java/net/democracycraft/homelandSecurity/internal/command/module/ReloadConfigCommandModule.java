package net.democracycraft.homelandSecurity.internal.command.module;

import net.democracycraft.homelandSecurity.internal.util.StyledLog;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.kyori.adventure.text.Component;
import org.bukkit.command.CommandSender;
import org.jetbrains.annotations.NotNull;
import org.jspecify.annotations.NonNull;

import java.util.List;

public class ReloadConfigCommandModule implements CommandModule{

    private final HomelandSecurity plugin;

    public ReloadConfigCommandModule(@NotNull HomelandSecurity plugin) {
        this.plugin = plugin;
    }

    @Override
    public @NotNull String getName() {
        return "reload";
    }

    @Override
    public @NotNull Component getDescription() {
        return Component.text("Reloads the plugin's configs and tools");
    }

    @Override
    public int getMinArgs() {
        return 0;
    }

    @Override
    public @NotNull List<@NotNull String> getCompletions(@NotNull CommandSender sender, @NotNull String[] args) {
        return List.of();
    }

    @Override
    public boolean execute(@NotNull CommandSender sender, @NonNull @NotNull String[] args) {
        sender.sendMessage("Reloading HomelandSecurity configs...");
        plugin.reloadHomelandSecurity()
            .thenRun(() -> plugin.getServer().getScheduler().runTask(plugin, () -> {
                // Reload tools after configs are loaded (only if InvestigationManager is ready)
                if (plugin.isInvestigationManagerReady()) {
                    plugin.reloadTools();

                    sender.sendMessage("HomelandSecurity configs and tools reloaded successfully. total clues [" +    plugin.getToolRegistry().getAllTools().size() + "]");
                } else {
                    sender.sendMessage("HomelandSecurity configs reloaded. Tools not reloaded (InvestigationManager not ready).");
                }

                plugin.getJailingManager().load();
                sender.sendMessage("Loaded jail history");

                plugin.getInvestigationScannerLocations().reloadAsync()
                        .thenRun(() -> sender.sendMessage("Reloaded scanner locations"));
            }))
            .exceptionally(throwable -> {
                StyledLog.error(plugin.getComponentLogger(), "Reload", "An error occurred while reloading the config:");
                throwable.printStackTrace();
                sender.sendMessage("Error reloading HomelandSecurity. Check console for details.");
                return null;
            });
        return true;
    }

    @Override
    public @NotNull List<String> getPermissions() {
        return List.of("homelandsecurity.reload");
    }
}
