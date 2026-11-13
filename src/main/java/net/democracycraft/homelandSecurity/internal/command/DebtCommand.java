package net.democracycraft.homelandSecurity.internal.command;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.internal.service.FineCollectionService;
import net.democracycraft.homelandSecurity.api.util.DisplayValues;
import net.democracycraft.homelandSecurity.internal.gameplay.debt.ChatFineNotices;
import net.democracycraft.homelandSecurity.internal.gameplay.debt.FineDebt;
import net.democracycraft.homelandSecurity.internal.gameplay.debt.FineDebts;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record.MyDebtsMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record.OutstandingDebtsMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.MenuNavigator;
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
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * {@code /debt} - the fines a player still owes, and paying them now.
 * <ul>
 *   <li>{@code /debt} opens My Debts: what you owe, fine by fine, with Pay All.</li>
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
                debt.permission(CommandPlayers.anyOf(MyDebtsMenu.PERMISSION,
                                OutstandingDebtsMenu.PERMISSION))
                        .optional(TARGET, StringParser.stringParser(),
                                CommandPlayers.onlineNamesFor(OutstandingDebtsMenu.PERMISSION))
                        .commandDescription(Description.of("Show the fines you, or another player, still owe"))
                        .handler(this::show)
                        .build(),
                debt.literal("pay")
                        .permission(MyDebtsMenu.PERMISSION.getPermission())
                        .commandDescription(Description.of("Pay what your balance holds toward your fines now"))
                        .handler(this::pay)
                        .build()
        );
    }

    private void show(@NotNull CommandContext<Source> context) {
        CommandSender sender = context.sender().source();
        String typed = context.<String>optional(TARGET).orElse(null);

        if (typed == null) {
            Optional<Player> asPlayer = CommandPlayers.playerOrTell(sender, MessageKeys.DEBT_PLAYERS_ONLY);
            if (asPlayer.isEmpty()) {
                return;
            }
            Player player = asPlayer.get();
            // The command also lets in a player who may only see others' fines; My Debts would not open.
            if (!MyDebtsMenu.PERMISSION.has(player)) {
                Messages.send(player, MessageKeys.DEBT_OWN_NO_PERMISSION);
                return;
            }
            MyDebtsMenu.open(player, plugin, MenuNavigator.Placement.ROOT);
            return;
        }

        if (!OutstandingDebtsMenu.PERMISSION.has(sender)) {
            Messages.send(sender, MessageKeys.DEBT_OTHERS_NO_PERMISSION);
            return;
        }

        CommandPlayers.withTarget(plugin, sender, typed,
                target -> list(sender, target.uniqueIdentifier(), target.name()));
    }

    /**
     * Lists one player's debts in chat. The government each is owed to is named by Treasury, which is a
     * database read, so the lines wait for every name and are sent together, in order.
     *
     * @param otherName the player's name when it is somebody else, or null when it is the sender
     */
    private void list(@NotNull CommandSender sender, @NotNull UUID debtor, @Nullable String otherName) {
        Optional<FineDebts> ledger = fineDebtsOrTell(plugin, sender);
        if (ledger.isEmpty()) {
            return;
        }
        FineDebts debts = ledger.get();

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
        Optional<Player> asPlayer = CommandPlayers.playerOrTell(context.sender().source(), MessageKeys.DEBT_PLAYERS_ONLY);
        if (asPlayer.isEmpty()) {
            return;
        }
        Player player = asPlayer.get();
        Optional<FineDebts> ledger = fineDebtsOrTell(plugin, player);
        if (ledger.isEmpty()) {
            return;
        }
        FineDebts debts = ledger.get();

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
     * The fine ledger, or empty - having told the sender in chat - while the plugin is still starting.
     * For the commands that answer in chat; a screen says so for itself.
     */
    public static @NotNull Optional<FineDebts> fineDebtsOrTell(@NotNull HomelandSecurity plugin, @NotNull CommandSender sender) {
        Optional<FineDebts> debts = plugin.findFineDebts();
        if (debts.isEmpty()) {
            Messages.send(sender, MessageKeys.DEBT_LOADING);
        }
        return debts;
    }

    private @NotNull String money(long cents) {
        return Cents.format(plugin.getPayoutService(), cents);
    }
}
