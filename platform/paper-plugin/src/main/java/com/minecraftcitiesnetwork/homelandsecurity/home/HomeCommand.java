package com.minecraftcitiesnetwork.homelandsecurity.home;

import com.mojang.brigadier.Command;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandArguments;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandRegistration;
import com.minecraftcitiesnetwork.homelandsecurity.command.HelpCommand;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * A bare {@code /hs} - opens Home for a player. The console gets the {@code /hs help} list instead.
 * <p>
 * The command is the root itself, with no word after it. A word after the root is matched before
 * the root's own handler, so every {@code /hs <name>} command still runs as before.
 */
public final class HomeCommand {

    private HomeCommand() {
    }

    public static void register(@NotNull CommandRegistration commands, @NotNull HomeHost plugin) {
        // Unpermissioned: Home shows only the buttons the viewer may use.
        commands.hs().executes(context -> {
            CommandSender sender = CommandArguments.sender(context);
            if (sender instanceof Player player) {
                HomeMenu.openRoot(player, plugin);
            } else {
                HelpCommand.show(commands, plugin, sender);
            }
            return Command.SINGLE_SUCCESS;
        });
        commands.help("/hs", "Opens Home, with a button for each screen you may use");
    }
}
