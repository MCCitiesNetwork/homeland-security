package net.democracycraft.homelandSecurity.internal.command;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.internal.service.FineCollectionService;
import net.democracycraft.homelandSecurity.api.util.DisplayValues;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.democracycraft.homelandSecurity.internal.gameplay.debt.ChatFineNotices;
import net.democracycraft.homelandSecurity.internal.gameplay.debt.FineDebt;
import net.democracycraft.homelandSecurity.internal.gameplay.debt.FineDebts;
import net.democracycraft.homelandSecurity.internal.service.Cents;
import net.democracycraft.homelandSecurity.internal.util.message.MessageKeys;
import net.democracycraft.homelandSecurity.internal.util.message.Messages;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.incendo.cloud.Command;
import org.incendo.cloud.CommandManager;
import org.incendo.cloud.context.CommandContext;
import org.incendo.cloud.description.Description;
import org.incendo.cloud.paper.util.sender.Source;
import org.incendo.cloud.parser.standard.StringParser;
import org.incendo.cloud.permission.Permission;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * {@code /debt} - the fines a player still owes, and paying them now.
 * <ul>
 *   <li>{@code /debt} lists what you owe, fine by fine.</li>
 *   <li>{@code /debt pay} takes what your balance holds toward it now, rather than waiting for the
 *       next collection.</li>
 *   <li>{@code /debt <player>} lists what somebody else owes, for staff.</li>
 * </ul>
 * Also under {@code /hs debt}. Forgiving a debt is an admin command, {@code /hs admin debt}.
 */
public final class DebtCommand implements HomelandSecurityCommandBean {

    private static final String TARGET = "player";

    private final @NotNull HomelandSecurity plugin;

    public DebtCommand(@NotNull HomelandSecurity plugin) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
    }

    @Override
    public @NotNull List<Command<? extends Source>> commands(@NotNull Command.Builder<Source> builder) {
        return build(builder.literal("debt"));
    }

    /**
     * The same commands under the top-level {@code /debt} name, on the very handlers the subcommands
     * run, so the short name and the long one cannot drift apart.
     */
    public @NotNull List<Command<? extends Source>> shortcutCommands(@NotNull CommandManager<Source> manager) {
        return build(manager.commandBuilder("debt"));
    }

    private @NotNull List<Command<? extends Source>> build(@NotNull Command.Builder<Source> debt) {
        return List.of(
                debt.permission(Permission.anyOf(
                                Permission.permission(HomelandSecurityPermission.DEBT.getPermission()),
                                Permission.permission(HomelandSecurityPermission.DEBT_OTHERS.getPermission())))
                        .optional(TARGET, StringParser.stringParser(),
                                CommandPlayers.onlineNamesFor(HomelandSecurityPermission.DEBT_OTHERS))
                        .commandDescription(Description.of("Show the fines you, or another player, still owe"))
                        .handler(this::show)
                        .build(),
                debt.literal("pay")
                        .permission(HomelandSecurityPermission.DEBT.getPermission())
                        .commandDescription(Description.of("Pay what your balance holds toward your fines now"))
                        .handler(this::pay)
                        .build()
        );
    }

    private void show(@NotNull CommandContext<Source> context) {
        CommandSender sender = context.sender().source();
        String typed = context.<String>optional(TARGET).orElse(null);

        if (typed == null) {
            Player player = CommandPlayers.playerOrTell(sender, MessageKeys.DEBT_PLAYERS_ONLY);
            if (player == null) {
                return;
            }
            list(sender, player.getUniqueId(), null);
            return;
        }

        if (!HomelandSecurityPermission.DEBT_OTHERS.has(sender)) {
            Messages.send(sender, MessageKeys.DEBT_OTHERS_NO_PERMISSION);
            return;
        }

        CommandPlayers.withTarget(plugin, sender, typed,
                target -> list(sender, target.uniqueIdentifier(), target.name()));
    }

    /**
     * Lists one player's debts. The government each is owed to is named by Treasury, which is a
     * database read, so the lines wait for every name and are sent together, in order.
     *
     * @param otherName the player's name when it is somebody else, or null when it is the sender
     */
    private void list(@NotNull CommandSender sender, @NotNull UUID debtor, @Nullable String otherName) {
        FineDebts debts = fineDebtsOrTell(plugin, sender);
        if (debts == null) {
            return;
        }

        List<FineDebt> owed = debts.outstandingDebts(debtor);
        if (owed.isEmpty()) {
            if (otherName == null) {
                Messages.send(sender, MessageKeys.DEBT_NONE);
            } else {
                Messages.send(sender, MessageKeys.DEBT_NONE_OTHER, Messages.value("player", otherName));
            }
            return;
        }

        FineCollectionService collection = plugin.getFineCollectionService();
        Map<String, CompletableFuture<String>> names = new HashMap<>();
        for (FineDebt debt : owed) {
            names.computeIfAbsent(debt.government(), government -> collection.displayName(government)
                    .exceptionally(ex -> null));
        }

        CompletableFuture.allOf(names.values().toArray(new CompletableFuture<?>[0]))
                .whenComplete((ignored, failure) -> plugin.getServer().getScheduler().runTask(plugin, () -> {
                    String total = money(debts.outstandingCents(debtor));
                    if (otherName == null) {
                        Messages.send(sender, MessageKeys.DEBT_LIST_HEADER, Messages.value("owed", total));
                    } else {
                        Messages.send(sender, MessageKeys.DEBT_LIST_HEADER_OTHER,
                                Messages.value("player", otherName), Messages.value("owed", total));
                    }

                    for (FineDebt debt : owed) {
                        String government = names.get(debt.government()).getNow(null);
                        Messages.send(sender, MessageKeys.DEBT_LIST_LINE,
                                Messages.value("amount", money(debt.remainingCents())),
                                // Never the raw flag value, which may be a UUID.
                                Messages.value("government", government != null
                                        ? government : Messages.template(MessageKeys.DEBT_UNNAMED_GOVERNMENT)),
                                Messages.value("reason", ChatFineNotices.readableReason(debt.reason())),
                                Messages.value("date", DisplayValues.since(debt.leviedAtEpochMs())));
                    }
                }));
    }

    private void pay(@NotNull CommandContext<Source> context) {
        Player player = CommandPlayers.playerOrTell(context.sender().source(), MessageKeys.DEBT_PLAYERS_ONLY);
        if (player == null) {
            return;
        }
        FineDebts debts = fineDebtsOrTell(plugin, player);
        if (debts == null) {
            return;
        }

        UUID debtor = player.getUniqueId();
        if (debts.outstandingCents(debtor) <= 0L) {
            Messages.send(player, MessageKeys.DEBT_NONE);
            return;
        }
        if (!plugin.getFineCollectionService().isAvailable()) {
            Messages.send(player, MessageKeys.DEBT_UNAVAILABLE);
            return;
        }

        // Whatever is taken is announced by the collection itself, the same line the timer's uses.
        debts.collect(debtor).whenComplete((taken, failure) -> plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (player.isOnline() && (failure != null || taken == null || taken <= 0L)) {
                Messages.send(player, MessageKeys.DEBT_PAY_NOTHING_TAKEN,
                        Messages.value("owed", money(debts.outstandingCents(debtor))));
            }
        }));
    }

    /**
     * The fine ledger, or null - having told the sender - while the plugin is still starting.
     */
    public static @Nullable FineDebts fineDebtsOrTell(@NotNull HomelandSecurity plugin, @NotNull CommandSender sender) {
        try {
            return plugin.getFineDebts();
        } catch (IllegalStateException notReady) {
            Messages.send(sender, MessageKeys.COMMON_JAIL_SYSTEM_LOADING);
            return null;
        }
    }

    private @NotNull String money(long cents) {
        return Cents.format(plugin.getPayoutService(), cents);
    }
}
