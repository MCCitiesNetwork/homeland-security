package com.minecraftcitiesnetwork.homelandsecurity.admin;

import com.minecraftcitiesnetwork.homelandsecurity.api.permission.HomelandSecurityPermission;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandArguments;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandGates;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandPlayers;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandRegistration;
import com.minecraftcitiesnetwork.homelandsecurity.fine.Cents;
import com.minecraftcitiesnetwork.homelandsecurity.fine.FineDebts;
import com.minecraftcitiesnetwork.homelandsecurity.text.MessageKeys;
import com.minecraftcitiesnetwork.homelandsecurity.text.Messages;
import com.minecraftcitiesnetwork.homelandsecurity.util.Actors;
import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import org.bukkit.command.CommandSender;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;

/**
 * {@code /hs admin debt <player> forgive} - settles every fine a player still owes without collecting
 * the rest.
 * <p>
 * For a fine levied in error, and for one the console names as stuck: owed to a government with no
 * Treasury account, or sent to Treasury before a restart and never confirmed. What was already
 * collected stays collected; erasing the case the fine was for is what pays that back.
 */
public final class DebtAdminCommand {

    private static final @NotNull String PLAYER = "player";

    private DebtAdminCommand() {
    }

    public static void register(@NotNull CommandRegistration commands, @NotNull AdminHost plugin) {
        commands.admin().then(Commands.literal("debt")
                .requires(CommandGates.anyOf(HomelandSecurityPermission.ADMIN_TOOLS))
                .then(Commands.argument(PLAYER, StringArgumentType.word())
                        .suggests(CommandPlayers.onlineNames())
                        .then(Commands.literal("forgive")
                                .executes(context -> forgive(plugin, context)))));
        commands.help("/hs admin debt <player> forgive", "Settles every fine a player owes without collecting the rest",
                HomelandSecurityPermission.ADMIN_TOOLS);
    }

    private static int forgive(@NotNull AdminHost plugin, @NotNull CommandContext<CommandSourceStack> context) {
        CommandSender sender = CommandArguments.sender(context);
        CommandPlayers.withTarget(plugin, sender, CommandArguments.string(context, PLAYER), target -> {
            Optional<FineDebts> ledger = plugin.findFineDebts();
            if (ledger.isEmpty()) {
                Messages.send(sender, MessageKeys.DEBT_LOADING);
                return;
            }
            FineDebts debts = ledger.get();

            long forgiven = debts.forgive(target.uniqueIdentifier(), Actors.identifier(sender));
            if (forgiven <= 0L) {
                Messages.send(sender, MessageKeys.DEBT_NONE_OTHER, Messages.value("player", target.name()));
                return;
            }
            Messages.send(sender, MessageKeys.DEBT_FORGIVEN,
                    Messages.value("amount", Cents.format(plugin.payoutService(), forgiven)),
                    Messages.value("player", target.name()));
        });
        return Command.SINGLE_SUCCESS;
    }
}
