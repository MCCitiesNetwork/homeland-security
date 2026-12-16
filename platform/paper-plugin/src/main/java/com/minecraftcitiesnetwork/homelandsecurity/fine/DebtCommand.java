package com.minecraftcitiesnetwork.homelandsecurity.fine;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import com.minecraftcitiesnetwork.homelandsecurity.api.util.DisplayValues;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandArguments;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandGates;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandPlayers;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandRegistration;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.MenuNavigator;
import com.minecraftcitiesnetwork.homelandsecurity.text.MessageKeys;
import com.minecraftcitiesnetwork.homelandsecurity.text.Messages;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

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
public final class DebtCommand {

    private static final @NotNull String TARGET = "player";

    /** What a bare {@code /debt} does, which is also what the server's {@code /help} says of it. */
    private static final @NotNull String SHOW_DESCRIPTION = "Show the fines you, or another player, still owe";

    private DebtCommand() {
    }

    public static void register(@NotNull CommandRegistration commands, @NotNull FineHost plugin) {
        LiteralArgumentBuilder<CommandSourceStack> debt = Commands.literal("debt");
        addTo(debt, plugin);
        commands.hs().then(debt);
        // The same commands under the top-level /debt name, on the very handlers the subcommands
        // run, so the short name and the long one cannot drift apart.
        addTo(commands.root("debt", SHOW_DESCRIPTION), plugin);

        commands.help("/hs debt [player]", SHOW_DESCRIPTION, MyDebtsMenu.PERMISSION, OutstandingDebtsMenu.PERMISSION);
        commands.help("/hs debt pay", "Pay what your balance holds toward your fines now", MyDebtsMenu.PERMISSION).playersOnly();
    }

    private static void addTo(@NotNull LiteralArgumentBuilder<CommandSourceStack> debt, @NotNull FineHost plugin) {
        Command<CommandSourceStack> show = context -> show(plugin, context);
        debt.requires(CommandGates.anyOf(MyDebtsMenu.PERMISSION, OutstandingDebtsMenu.PERMISSION))
                .executes(show)
                .then(Commands.argument(TARGET, StringArgumentType.word())
                        .suggests(CommandPlayers.onlineNamesFor(OutstandingDebtsMenu.PERMISSION))
                        .executes(show))
                .then(Commands.literal("pay")
                        .requires(CommandGates.anyOf(MyDebtsMenu.PERMISSION))
                        .executes(context -> pay(plugin, context)));
    }

    private static int show(@NotNull FineHost plugin, @NotNull CommandContext<CommandSourceStack> context) {
        CommandSender sender = CommandArguments.sender(context);
        Optional<String> typed = CommandArguments.optionalString(context, TARGET);

        if (typed.isEmpty()) {
            Optional<Player> asPlayer = CommandPlayers.playerOrTell(sender, MessageKeys.DEBT_PLAYERS_ONLY);
            if (asPlayer.isEmpty()) {
                return Command.SINGLE_SUCCESS;
            }
            Player player = asPlayer.get();
            // The command also lets in a player who may only see others' fines; My Debts would not open.
            if (!MyDebtsMenu.PERMISSION.has(player)) {
                Messages.send(player, MessageKeys.DEBT_OWN_NO_PERMISSION);
                return Command.SINGLE_SUCCESS;
            }
            MyDebtsMenu.open(player, plugin, MenuNavigator.Placement.ROOT);
            return Command.SINGLE_SUCCESS;
        }

        if (!OutstandingDebtsMenu.PERMISSION.has(sender)) {
            Messages.send(sender, MessageKeys.DEBT_OTHERS_NO_PERMISSION);
            return Command.SINGLE_SUCCESS;
        }

        CommandPlayers.withTarget(plugin, sender, typed.orElseThrow(),
                target -> list(plugin, sender, target.uniqueIdentifier(), target.name()));
        return Command.SINGLE_SUCCESS;
    }

    /**
     * Lists one player's debts in chat. The government each is owed to is named by Treasury, which is a
     * database read, so the lines wait for every name and are sent together, in order.
     *
     * @param otherName the name of the player whose debts are listed
     */
    private static void list(@NotNull FineHost plugin, @NotNull CommandSender sender, @NotNull UUID debtor, @NotNull String otherName) {
        Optional<FineDebts> ledger = fineDebtsOrTell(plugin, sender);
        if (ledger.isEmpty()) {
            return;
        }
        FineDebts debts = ledger.get();

        List<FineDebt> owed = debts.outstandingDebts(debtor);
        if (owed.isEmpty()) {
            Messages.send(sender, MessageKeys.DEBT_NONE_OTHER, Messages.value("player", otherName));
            return;
        }

        FineCollectionService collection = plugin.fineCollectionService();
        Map<String, CompletableFuture<Optional<String>>> names = new HashMap<>();
        for (FineDebt debt : owed) {
            names.computeIfAbsent(debt.government(), government -> collection.displayName(government)
                    .exceptionally(ex -> Optional.empty()));
        }

        CompletableFuture.allOf(names.values().toArray(new CompletableFuture<?>[0]))
                .whenComplete((ignored, failure) -> plugin.plugin().getServer().getScheduler().runTask(plugin.plugin(), () -> {
                    String total = money(plugin, debts.outstandingCents(debtor));
                    Messages.send(sender, MessageKeys.DEBT_LIST_HEADER_OTHER,
                            Messages.value("player", otherName), Messages.value("owed", total));

                    for (FineDebt debt : owed) {
                        Optional<String> government = Objects
                                .requireNonNull(names.get(debt.government()), "Every owed government was asked for its name above.")
                                .getNow(Optional.empty());
                        Messages.send(sender, MessageKeys.DEBT_LIST_LINE,
                                Messages.value("amount", money(plugin, debt.remainingCents())),
                                // Never the raw flag value, which may be a UUID.
                                Messages.value("government", government
                                        .orElseGet(() -> Messages.template(MessageKeys.DEBT_UNNAMED_GOVERNMENT))),
                                Messages.value("reason", debt.reason().map(ChatFineNotices::readableReason).orElseGet(ChatFineNotices::noReason)),
                                Messages.value("date", DisplayValues.since(debt.leviedAtEpochMs())));
                    }
                }));
    }

    private static int pay(@NotNull FineHost plugin, @NotNull CommandContext<CommandSourceStack> context) {
        Optional<Player> asPlayer = CommandPlayers.playerOrTell(CommandArguments.sender(context), MessageKeys.DEBT_PLAYERS_ONLY);
        if (asPlayer.isEmpty()) {
            return Command.SINGLE_SUCCESS;
        }
        Player player = asPlayer.get();
        Optional<FineDebts> ledger = fineDebtsOrTell(plugin, player);
        if (ledger.isEmpty()) {
            return Command.SINGLE_SUCCESS;
        }
        FineDebts debts = ledger.get();

        UUID debtor = player.getUniqueId();
        if (debts.outstandingCents(debtor) <= 0L) {
            Messages.send(player, MessageKeys.DEBT_NONE);
            return Command.SINGLE_SUCCESS;
        }
        if (!plugin.fineCollectionService().isAvailable()) {
            Messages.send(player, MessageKeys.DEBT_UNAVAILABLE);
            return Command.SINGLE_SUCCESS;
        }

        // Whatever is taken is announced by the collection itself, the same line the timer's uses.
        debts.collect(debtor).whenComplete((taken, failure) -> plugin.plugin().getServer().getScheduler().runTask(plugin.plugin(), () -> {
            if (player.isOnline() && (failure != null || taken == null || taken <= 0L)) {
                Messages.send(player, MessageKeys.DEBT_PAY_NOTHING_TAKEN,
                        Messages.value("owed", money(plugin, debts.outstandingCents(debtor))));
            }
        }));
        return Command.SINGLE_SUCCESS;
    }

    /**
     * The fine ledger, or empty - having told the sender in chat - while the plugin is still starting.
     * For the commands that answer in chat; a screen says so for itself.
     */
    public static @NotNull Optional<FineDebts> fineDebtsOrTell(@NotNull FineHost plugin, @NotNull CommandSender sender) {
        Optional<FineDebts> debts = plugin.findFineDebts();
        if (debts.isEmpty()) {
            Messages.send(sender, MessageKeys.DEBT_LOADING);
        }
        return debts;
    }

    private static @NotNull String money(@NotNull FineHost plugin, long cents) {
        return Cents.format(plugin.payoutService(), cents);
    }
}
