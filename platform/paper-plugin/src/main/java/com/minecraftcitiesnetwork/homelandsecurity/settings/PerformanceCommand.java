package com.minecraftcitiesnetwork.homelandsecurity.settings;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.context.CommandContext;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import java.util.Optional;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandArguments;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandPlayers;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandRegistration;
import com.minecraftcitiesnetwork.homelandsecurity.text.MessageKeys;
import com.minecraftcitiesnetwork.homelandsecurity.text.Messages;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * {@code /hs performance on|off} - the per-player performance mode.
 * <p>
 * While on, scene corpses render only when the player stands inside the crime scene. No
 * permission on purpose: what a player's own client renders is theirs to decide.
 */
public final class PerformanceCommand {

    private PerformanceCommand() {
    }

    public static void register(@NotNull CommandRegistration commands, @NotNull SettingsHost plugin) {
        commands.hs().then(Commands.literal("performance")
                .then(Commands.literal("on").executes(context -> toggle(plugin, context, true)))
                .then(Commands.literal("off").executes(context -> toggle(plugin, context, false))));
        commands.help("/hs performance on", "Only render scene corpses while you are inside the scene").playersOnly();
        commands.help("/hs performance off", "Render scene corpses normally again").playersOnly();
    }

    private static int toggle(@NotNull SettingsHost plugin, @NotNull CommandContext<CommandSourceStack> context, boolean on) {
        Optional<Player> asPlayer = CommandPlayers.playerOrTell(CommandArguments.sender(context), MessageKeys.PERFORMANCE_PLAYERS_ONLY);
        if (asPlayer.isEmpty()) {
            return Command.SINGLE_SUCCESS;
        }
        Player player = asPlayer.get();

        plugin.performanceModeManager().setEnabled(player, on);
        // Confirms the state either way: repeating the command is an idempotent no-op, not an error.
        Messages.send(player, on ? MessageKeys.PERFORMANCE_ON : MessageKeys.PERFORMANCE_OFF);
        return Command.SINGLE_SUCCESS;
    }
}
