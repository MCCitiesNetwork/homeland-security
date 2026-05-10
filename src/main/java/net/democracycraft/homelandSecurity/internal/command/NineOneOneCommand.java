package net.democracycraft.homelandSecurity.internal.command;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.service.EmergencyManager;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.target.CorpseTargetResolver;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * Executor for the literal `/911` command. Uses "emergency" internals.
 */
public class NineOneOneCommand implements CommandExecutor {

    private final HomelandSecurity plugin;
    private final CorpseTargetResolver corpseTargetResolver;

    public NineOneOneCommand(@NotNull HomelandSecurity plugin) {
        this.plugin = plugin;
        this.corpseTargetResolver = new CorpseTargetResolver(plugin);
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(Component.text("Only players may submit emergency reports.", NamedTextColor.RED));
            return false;
        }

        if (args.length > 0) {
            player.sendMessage(Component.text("Usage: /911 (look at the corpse)", NamedTextColor.RED));
            return false;
        }

        corpseTargetResolver
                .resolve(player)
                .ifPresentOrElse(investigation -> {
            EmergencyManager manager = plugin.getEmergencyManager();
            manager.submitReport(
                    investigation.getUniqueIdentifier(),
                    player.getUniqueId()
            ).thenAccept(dto ->
                    player.sendMessage(
                            Component.text("Emergency submitted for targeted corpse: " + dto.id(),
                                    NamedTextColor.GREEN)
                    )
            ).exceptionally(t -> {
                player.sendMessage(
                        Component.text("Failed to submit emergency: " + t.getMessage(),
                                NamedTextColor.RED)
                );
                return null;
            });
        }, () -> player.sendMessage(
                Component.text("No corpse targeted. Look at the corpse and try /911.",
                        NamedTextColor.RED)
                ));

        return true;
    }
}



