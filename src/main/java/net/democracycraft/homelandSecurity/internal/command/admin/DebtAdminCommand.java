package net.democracycraft.homelandSecurity.internal.command.admin;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.democracycraft.homelandSecurity.internal.command.CommandPlayers;
import net.democracycraft.homelandSecurity.internal.command.DebtCommand;
import net.democracycraft.homelandSecurity.internal.command.HomelandSecurityCommandBean;
import net.democracycraft.homelandSecurity.internal.gameplay.debt.FineDebts;
import net.democracycraft.homelandSecurity.internal.service.Cents;
import net.democracycraft.homelandSecurity.internal.util.Actors;
import net.democracycraft.homelandSecurity.internal.util.message.MessageKeys;
import net.democracycraft.homelandSecurity.internal.util.message.Messages;
import org.bukkit.command.CommandSender;
import org.incendo.cloud.Command;
import org.incendo.cloud.context.CommandContext;
import org.incendo.cloud.description.Description;
import org.incendo.cloud.paper.util.sender.Source;
import org.incendo.cloud.parser.standard.StringParser;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * {@code /hs admin debt <player> forgive} - settles every fine a player still owes without collecting
 * the rest.
 * <p>
 * For a fine levied in error, and for one the console names as stuck: owed to a government with no
 * Treasury account, or sent to Treasury before a restart and never confirmed. What was already
 * collected stays collected; erasing the case the fine was for is what pays that back.
 */
public record DebtAdminCommand(@NotNull HomelandSecurity plugin) implements HomelandSecurityCommandBean {

    private static final String PLAYER = "player";

    public DebtAdminCommand {
        Objects.requireNonNull(plugin, "plugin");
    }

    @Override
    public @NotNull List<Command<? extends Source>> commands(@NotNull Command.Builder<Source> builder) {
        return List.of(
                builder.literal("admin")
                        .literal("debt")
                        .permission(HomelandSecurityPermission.ADMIN_TOOLS.getPermission())
                        .required(PLAYER, StringParser.stringParser(), CommandPlayers.onlineNames())
                        .literal("forgive")
                        .commandDescription(Description.of("Settles every fine a player owes without collecting the rest"))
                        .handler(this::forgive)
                        .build());
    }

    private void forgive(@NotNull CommandContext<Source> context) {
        CommandSender sender = context.sender().source();
        CommandPlayers.withTarget(plugin, sender, context.get(PLAYER), target -> {
            Optional<FineDebts> ledger = DebtCommand.fineDebtsOrTell(plugin, sender);
            if (ledger.isEmpty()) {
                return;
            }
            FineDebts debts = ledger.get();

            long forgiven = debts.forgive(target.uniqueIdentifier(), Actors.identifier(sender));
            if (forgiven <= 0L) {
                Messages.send(sender, MessageKeys.DEBT_NONE_OTHER, Messages.value("player", target.name()));
                return;
            }
            Messages.send(sender, MessageKeys.DEBT_FORGIVEN,
                    Messages.value("amount", Cents.format(plugin.getPayoutService(), forgiven)),
                    Messages.value("player", target.name()));
        });
    }
}
