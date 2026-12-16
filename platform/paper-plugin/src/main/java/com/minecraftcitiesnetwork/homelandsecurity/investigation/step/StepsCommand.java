package com.minecraftcitiesnetwork.homelandsecurity.investigation.step;

import com.minecraftcitiesnetwork.homelandsecurity.investigation.InvestigationHost;
import com.mojang.brigadier.Command;
import com.mojang.brigadier.context.CommandContext;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import java.util.Optional;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.Investigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationTitles;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.step.DetectiveStepManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.permission.HomelandSecurityPermission;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandArguments;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandGates;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandPlayers;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandRegistration;
import com.minecraftcitiesnetwork.homelandsecurity.command.InvestigationArgument;
import com.minecraftcitiesnetwork.homelandsecurity.text.MessageKeys;
import com.minecraftcitiesnetwork.homelandsecurity.text.Messages;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * The step action bar's switches.
 * <ul>
 *   <li>{@code /hs steps on} / {@code /hs steps off} - show or hide the step action bar</li>
 *   <li>{@code /hs steps set <case>} - follow a specific case</li>
 * </ul>
 */
public final class StepsCommand {

    private static final @NotNull String CASE = "case";

    private StepsCommand() {
    }

    public static void register(@NotNull CommandRegistration commands, @NotNull InvestigationHost plugin) {
        InvestigationArgument own = InvestigationArgument.own(plugin);
        commands.hs().then(Commands.literal("steps")
                .requires(CommandGates.anyOf(HomelandSecurityPermission.DETECTIVE))
                .then(Commands.literal("on").executes(context -> setEnabled(plugin, context, true)))
                .then(Commands.literal("off").executes(context -> setEnabled(plugin, context, false)))
                .then(Commands.literal("set")
                        .then(own.node(CASE).executes(context -> set(plugin, own, context)))));
        commands.help("/hs steps on", "Shows your investigation step action bar", HomelandSecurityPermission.DETECTIVE).playersOnly();
        commands.help("/hs steps off", "Hides your investigation step action bar", HomelandSecurityPermission.DETECTIVE).playersOnly();
        commands.help("/hs steps set <case>", "Follows a specific investigation in the step action bar",
                HomelandSecurityPermission.DETECTIVE).playersOnly();
    }

    private static int setEnabled(
            @NotNull InvestigationHost plugin,
            @NotNull CommandContext<CommandSourceStack> context,
            boolean enabled) {
        CommandSender sender = CommandArguments.sender(context);
        Optional<Player> asPlayer = CommandPlayers.playerOrTell(sender, MessageKeys.STEPS_PLAYERS_ONLY);
        if (asPlayer.isEmpty()) {
            return Command.SINGLE_SUCCESS;
        }
        Player player = asPlayer.get();

        Optional<DetectiveStepManager> readyManager = stepManager(plugin, sender);
        if (readyManager.isEmpty()) {
            return Command.SINGLE_SUCCESS;
        }
        DetectiveStepManager stepManager = readyManager.get();

        stepManager.setActionBarEnabled(player, enabled);
        Messages.send(player, enabled ? MessageKeys.STEPS_ACTION_BAR_ENABLED : MessageKeys.STEPS_ACTION_BAR_DISABLED);
        return Command.SINGLE_SUCCESS;
    }

    private static int set(
            @NotNull InvestigationHost plugin,
            @NotNull InvestigationArgument own,
            @NotNull CommandContext<CommandSourceStack> context) {
        Optional<Investigation<?, ?>> found = own.resolveOrTell(context, CASE);
        if (found.isEmpty()) {
            return Command.SINGLE_SUCCESS;
        }
        CommandSender sender = CommandArguments.sender(context);
        Optional<Player> asPlayer = CommandPlayers.playerOrTell(sender, MessageKeys.STEPS_PLAYERS_ONLY);
        if (asPlayer.isEmpty()) {
            return Command.SINGLE_SUCCESS;
        }
        Player player = asPlayer.get();

        Optional<DetectiveStepManager> readyManager = stepManager(plugin, sender);
        if (readyManager.isEmpty()) {
            return Command.SINGLE_SUCCESS;
        }
        DetectiveStepManager stepManager = readyManager.get();

        Investigation<?, ?> investigation = found.get();

        // The argument widens to every case for anyone holding the override permission, and it does
        // not care whether a case is closed. Following one is narrower than seeing one: the action
        // bar walks the sender's own open work, so both are still checked here.
        if (!investigation.isDetective(player.getUniqueId()) || investigation.status().isClosed()) {
            Messages.send(player, MessageKeys.STEPS_NOT_A_DETECTIVE,
                    Messages.value("title", InvestigationTitles.display(investigation.title())));
            return Command.SINGLE_SUCCESS;
        }

        stepManager.pinInvestigation(player, investigation.uniqueIdentifier());
        stepManager.setActionBarEnabled(player, true);
        Messages.send(player, MessageKeys.STEPS_NOW_FOLLOWING, Messages.markup("title", investigation.title()));
        return Command.SINGLE_SUCCESS;
    }

    /** Empty once the sender has been told the step system is still coming up. */
    private static @NotNull Optional<DetectiveStepManager> stepManager(@NotNull InvestigationHost plugin, @NotNull CommandSender sender) {
        try {
            return Optional.of(plugin.detectiveStepManager());
        } catch (IllegalStateException notReady) {
            Messages.send(sender, MessageKeys.STEPS_SYSTEM_LOADING);
            return Optional.empty();
        }
    }
}
