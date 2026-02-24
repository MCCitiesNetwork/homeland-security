package net.democracycraft.homelandSecurity.internal.command.module;

import net.democracycraft.homelandSecurity.HomelandSecurity;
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
            .thenRun(() -> {
                // Reload tools after configs are loaded (only if InvestigationManager is ready)
                if (plugin.isInvestigationManagerReady()) {
                    plugin.reloadTools();
                    sender.sendMessage("HomelandSecurity configs and tools reloaded successfully.");
                } else {
                    sender.sendMessage("HomelandSecurity configs reloaded. Tools not reloaded (InvestigationManager not ready).");
                }
            })
            .exceptionally(throwable -> {
                plugin.getLogger().severe("An error occurred while reloading the config:");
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
