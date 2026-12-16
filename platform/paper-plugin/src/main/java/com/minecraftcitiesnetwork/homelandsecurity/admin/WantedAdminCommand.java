package com.minecraftcitiesnetwork.homelandsecurity.admin;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.command.brigadier.MessageComponentSerializer;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.WantedLevelHistoryEntryDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.CriminalRecord;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.WantedLevelChange;
import com.minecraftcitiesnetwork.homelandsecurity.api.economy.PayoutService;
import com.minecraftcitiesnetwork.homelandsecurity.api.util.DisplayValues;
import com.minecraftcitiesnetwork.homelandsecurity.api.permission.HomelandSecurityPermission;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandPlayers;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandArguments;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandGates;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandRegistration;
import com.minecraftcitiesnetwork.homelandsecurity.jail.WantedChargeLedger;
import com.minecraftcitiesnetwork.homelandsecurity.record.CaseRecordEraser;
import com.minecraftcitiesnetwork.homelandsecurity.record.StaffReasons;
import com.minecraftcitiesnetwork.homelandsecurity.fine.Cents;
import com.minecraftcitiesnetwork.homelandsecurity.util.Actors;
import com.minecraftcitiesnetwork.homelandsecurity.util.DurationUtil;
import com.minecraftcitiesnetwork.homelandsecurity.util.Failures;
import com.minecraftcitiesnetwork.homelandsecurity.profile.PlayerTargetResolver;
import com.minecraftcitiesnetwork.homelandsecurity.text.MessageKeys;
import com.minecraftcitiesnetwork.homelandsecurity.text.Messages;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.command.CommandSender;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * {@code /hs admin wanted <player> ...} - files, deletes and clears wanted charges.
 * <ul>
 *   <li>{@code add <points> <minutes> <fine> [reason]} files a charge, the fine in whole units of
 *       money and 0 for none. The minutes are required: a charge with no time of its own is priced
 *       at the jail dialog's minutes-per-wanted-point, which is there for charges filed before
 *       charges had time, not for new ones. The fine is levied when the player is jailed for the
 *       charge. The reason takes the rest of the line.</li>
 *   <li>{@code delete} lists every charge on the record by reason; {@code delete <reason>} says what
 *       deleting that one would take, and {@code delete <reason> confirm} - or
 *       {@code delete confirm <reason>} - deletes it as if it had never been filed. The reason
 *       tab-completes, with the charge's points, time and date in its tooltip.</li>
 *   <li>{@code clear} takes the level to zero, which settles every outstanding charge.</li>
 * </ul>
 * A delete leaves no trace, which is the difference from the Void Charge button on the wanted
 * entry screen: that one takes off the same, but keeps the charge under a reason for review. A deleted charge
 * takes with it whatever it alone led to - a jailing that answered only for it, that jailing's
 * release and escape - and a jailing it shared with other charges stays, with the charge's reason and
 * minutes taken out of it. That is {@link CaseRecordEraser}, the same rule a deleted case goes by.
 * <p>
 * There is no {@code set}. The level is made of charges and a sentence is added up from their time,
 * so a bare number cannot say which charge it came from.
 */
public final class WantedAdminCommand {

    private static final @NotNull String PLAYER = "player";
    private static final @NotNull String POINTS = "points";
    private static final @NotNull String MINUTES = "minutes";
    private static final @NotNull String CHARGE = "charge";
    private static final @NotNull String REASON = "reason";
    private static final @NotNull String FINE = "fine";

    private static final @NotNull String DEFAULT_ADD_REASON = "Admin wanted add";

    /** The confirm typed after a reason rather than before it, space included. */
    private static final @NotNull String TRAILING_CONFIRM = " confirm";

    private WantedAdminCommand() {
    }

    public static void register(@NotNull CommandRegistration commands, @NotNull AdminHost plugin) {
        commands.admin().then(tree(plugin));
        help(commands);
    }

    private static @NotNull LiteralArgumentBuilder<CommandSourceStack> tree(@NotNull AdminHost plugin) {
        Command<CommandSourceStack> add = context -> add(plugin, context);
        Command<CommandSourceStack> list = context -> listCharges(plugin, context);
        Command<CommandSourceStack> preview = context -> deleteCharge(plugin, context, false);
        Command<CommandSourceStack> delete = context -> deleteCharge(plugin, context, true);
        Command<CommandSourceStack> clear = context -> clear(plugin, context);

        return Commands.literal("wanted")
                .requires(CommandGates.anyOf(HomelandSecurityPermission.ADMIN_TOOLS))
                // A plain word rather than a player argument: the target may be offline or
                // never seen here, and PlayerTargetResolver reaches Mojang for it off the main
                // thread, where the Bukkit argument would block the server to do the same lookup.
                .then(Commands.argument(PLAYER, StringArgumentType.word())
                        .suggests(CommandPlayers.onlineNames())
                        .then(Commands.literal("add")
                                // Unbounded, because an amount out of range is a rule of the wanted system
                                // with its own message, not a malformed argument.
                                .then(Commands.argument(POINTS, IntegerArgumentType.integer())
                                        .then(Commands.argument(MINUTES, IntegerArgumentType.integer())
                                                // Whole units, as the charge dialog's slider gives them, and 0 for no fine.
                                                // Before the reason and not optional: the reason takes the rest of the
                                                // line, so a number after it would be read as part of it, and an optional
                                                // one before it could not be told from a reason that starts with a number.
                                                // Bounded as the charge dialog's box is, so both refuse the same number as it is typed.
                                                .then(Commands.argument(FINE, LongArgumentType.longArg(0, Cents.MAX_FINE_WHOLE_UNITS))
                                                        .executes(add)
                                                        // Last, because it is free text and takes the rest of the line. It is what the
                                                        // charge reads as on the wanted history, the delete list and the next jailing.
                                                        .then(Commands.argument(REASON, StringArgumentType.greedyString())
                                                                .executes(add))))))
                        // The charge is named by its reason, which has spaces and so has to come last. The
                        // confirm therefore goes in front of it, on a node of its own: there is still no path
                        // from the preview to the deletion without typing the word.
                        .then(Commands.literal("delete")
                                .executes(list)
                                .then(chargeNode(plugin).executes(preview))
                                .then(Commands.literal("confirm")
                                        .then(chargeNode(plugin).executes(delete))))
                        .then(Commands.literal("clear")
                                .executes(clear)));
    }

    private static void help(@NotNull CommandRegistration commands) {
        commands.help("/hs admin wanted <player> add <points> <minutes> <fine> [reason]",
                "Files a wanted charge on a player", HomelandSecurityPermission.ADMIN_TOOLS);
        commands.help("/hs admin wanted <player> delete", "Lists every charge on a player's record",
                HomelandSecurityPermission.ADMIN_TOOLS);
        commands.help("/hs admin wanted <player> delete <charge>", "Shows what deleting one charge would erase",
                HomelandSecurityPermission.ADMIN_TOOLS);
        commands.help("/hs admin wanted <player> delete confirm <charge>",
                "Deletes one charge as if it had never been filed", HomelandSecurityPermission.ADMIN_TOOLS);
        commands.help("/hs admin wanted <player> clear",
                "Clears a player's wanted level, settling every outstanding charge", HomelandSecurityPermission.ADMIN_TOOLS);
    }

    private static @NotNull RequiredArgumentBuilder<CommandSourceStack, String> chargeNode(@NotNull AdminHost plugin) {
        return Commands.argument(CHARGE, StringArgumentType.greedyString()).suggests(chargeSuggestions(plugin));
    }

    private static int add(@NotNull AdminHost plugin, @NotNull CommandContext<CommandSourceStack> context) {
        CommandSender sender = CommandArguments.sender(context);
        String playerArg = CommandArguments.string(context, PLAYER);
        int points = CommandArguments.integer(context, POINTS);
        int minutes = CommandArguments.integer(context, MINUTES);
        String reason = CommandArguments.optionalString(context, REASON).orElse(DEFAULT_ADD_REASON);
        long fineCents = Cents.ofWholeUnits(CommandArguments.longValue(context, FINE));

        if (points < 1) {
            Messages.send(sender, MessageKeys.ADMIN_WANTED_POINTS_TOO_LOW);
            return Command.SINGLE_SUCCESS;
        }
        if (minutes < 0) {
            Messages.send(sender, MessageKeys.ADMIN_WANTED_MINUTES_NEGATIVE);
            return Command.SINGLE_SUCCESS;
        }

        String actor = Actors.identifier(sender);
        withRecord(plugin, sender, playerArg, record -> {
            int oldLevel = record.wantedLevel();
            record.recordWantedLevelChange(WantedLevelChange.of(actor, points)
                    .reason(reason).sentenceMinutes(minutes).fineCents(fineCents).build());
            reportLevel(plugin, sender, record, playerArg, oldLevel);
        });
        return Command.SINGLE_SUCCESS;
    }

    private static int listCharges(@NotNull AdminHost plugin, @NotNull CommandContext<CommandSourceStack> context) {
        CommandSender sender = CommandArguments.sender(context);
        String playerArg = CommandArguments.string(context, PLAYER);

        withRecord(plugin, sender, playerArg, record -> {
            List<NamedCharge> charges = namedCharges(record);
            if (charges.isEmpty()) {
                Messages.send(sender, MessageKeys.ADMIN_WANTED_NO_CHARGES, Messages.value("player", playerArg));
                return;
            }

            int minutesPerUntimedPoint = minutesPerUntimedPoint(plugin);
            Messages.send(sender, MessageKeys.ADMIN_WANTED_CHARGES_HEADER, Messages.value("player", playerArg));
            for (NamedCharge charge : charges) {
                Messages.send(sender, MessageKeys.ADMIN_WANTED_CHARGE_LINE, chargeValues(charge, minutesPerUntimedPoint, plugin.payoutService()));
            }
        });
        return Command.SINGLE_SUCCESS;
    }

    /**
     * A charge with the name a command refers to it by: its reason, with {@code #1}, {@code #2}, ...
     * after it when more than one charge on the record shares that reason.
     */
    private record NamedCharge(@NotNull String name, @NotNull WantedLevelHistoryEntryDto charge) {
    }

    /**
     * Every charge on the record, served or not, newest first, each with its name.
     * <p>
     * A reason on its own is the name when it is unique. Two charges filed for the same thing - two
     * trespasses - are numbered among themselves, newest first, so each still has a name that means
     * exactly one charge. Only a later charge with the same reason can move those numbers.
     */
    private static @NotNull List<NamedCharge> namedCharges(@NotNull CriminalRecord record) {
        List<WantedLevelHistoryEntryDto> charges = record.wantedLevelHistory().stream()
                .filter(WantedLevelHistoryEntryDto::isCharge)
                .sorted(Comparator.comparingLong(WantedLevelHistoryEntryDto::changedAtEpochMs).reversed())
                .toList();

        Map<String, Integer> totals = new HashMap<>();
        for (WantedLevelHistoryEntryDto charge : charges) {
            totals.merge(reasonKey(charge), 1, Integer::sum);
        }

        Map<String, Integer> seen = new HashMap<>();
        List<NamedCharge> named = new ArrayList<>();
        for (WantedLevelHistoryEntryDto charge : charges) {
            String reason = reasonOf(charge);
            String key = reasonKey(charge);
            if (Objects.requireNonNull(totals.get(key), "Every charge's reason was counted above.") > 1) {
                int occurrence = seen.merge(key, 1, Integer::sum);
                named.add(new NamedCharge(reason + " #" + occurrence, charge));
            } else {
                named.add(new NamedCharge(reason, charge));
            }
        }
        return named;
    }

    private static @NotNull Optional<NamedCharge> named(@NotNull List<NamedCharge> charges, @NotNull String name) {
        return charges.stream()
                .filter(charge -> charge.name().equalsIgnoreCase(name))
                .findFirst();
    }

    private static @NotNull String reasonKey(@NotNull WantedLevelHistoryEntryDto charge) {
        return reasonOf(charge).toLowerCase(Locale.ROOT);
    }

    /**
     * The reasons of the charges on the named player's record, each with a tooltip giving the rest of
     * what tells charges apart: points, time and when it was filed.
     * <p>
     * Only a player online or already known to this server is looked up. A Mojang round trip per
     * keystroke would leave completion trailing behind the typing, and a name the server has never
     * seen has no record to complete from.
     */
    private static @NotNull SuggestionProvider<CommandSourceStack> chargeSuggestions(@NotNull AdminHost plugin) {
        return (context, builder) -> {
            Optional<UUID> known = PlayerTargetResolver.knownId(StringArgumentType.getString(context, PLAYER));
            if (known.isEmpty()) {
                return builder.buildFuture();
            }
            UUID playerId = known.get();

            String typed = builder.getRemainingLowerCase();
            try {
                return plugin.playerRecordManager().findCriminalRecord(playerId)
                        .thenApply(record -> {
                            record.ifPresent(found -> addChargeSuggestions(plugin, builder, found, typed));
                            return builder.build();
                        })
                        .exceptionally(_ -> builder.build());
            } catch (IllegalStateException recordsNotReady) {
                return builder.buildFuture();
            }
        };
    }

    private static void addChargeSuggestions(
            @NotNull AdminHost plugin,
            @NotNull SuggestionsBuilder builder,
            @NotNull CriminalRecord record,
            @NotNull String typed
    ) {
        int minutesPerUntimedPoint = minutesPerUntimedPoint(plugin);

        for (NamedCharge charge : namedCharges(record)) {
            if (!charge.name().toLowerCase(Locale.ROOT).startsWith(typed)) {
                continue;
            }
            Component tooltip = Messages.of(MessageKeys.ADMIN_WANTED_CHARGE_TOOLTIP,
                    chargeValues(charge, minutesPerUntimedPoint, plugin.payoutService()));
            builder.suggest(charge.name(), MessageComponentSerializer.message().serialize(tooltip));
        }
    }

    /**
     * Previews or deletes the charge named by its reason. The name is matched whole, ignoring case,
     * so a partial reason never picks a charge on its own.
     */
    private static int deleteCharge(
            @NotNull AdminHost plugin, @NotNull CommandContext<CommandSourceStack> context, boolean confirmNode) {
        CommandSender sender = CommandArguments.sender(context);
        String playerArg = CommandArguments.string(context, PLAYER);
        String typed = CommandArguments.string(context, CHARGE).trim();

        withRecord(plugin, sender, playerArg, record -> {
            Optional<ChargeMatch> found = matchCharge(namedCharges(record), typed, confirmNode);
            if (found.isEmpty()) {
                Messages.send(sender, MessageKeys.ADMIN_WANTED_CHARGE_NOT_FOUND,
                        Messages.value("player", playerArg),
                        Messages.value("reason", typed));
                return;
            }

            Optional<CaseRecordEraser> foundEraser = plugin.findCaseRecordEraser();
            if (foundEraser.isEmpty()) {
                Messages.send(sender, MessageKeys.ADMIN_WANTED_ERASER_UNAVAILABLE);
                return;
            }
            CaseRecordEraser eraser = foundEraser.orElseThrow();
            ChargeMatch match = found.orElseThrow();
            if (match.confirmed()) {
                delete(sender, playerArg, record, eraser, match.charge());
            } else {
                preview(plugin, sender, playerArg, record, eraser, match.charge());
            }
        });
        return Command.SINGLE_SUCCESS;
    }

    /** The charge a delete names, and whether the confirm was typed. */
    private record ChargeMatch(@NotNull NamedCharge charge, boolean confirmed) {
    }

    /**
     * The charge named {@code typed}, matched whole. The reason takes the rest of the line, so
     * "delete <reason> confirm" - the order a case delete uses - arrives here as a reason ending in
     * the word. A charge really named that way is matched whole first, so the word is read as the
     * confirm only when nothing else could have been meant.
     */
    private static @NotNull Optional<ChargeMatch> matchCharge(
            @NotNull List<NamedCharge> charges, @NotNull String typed, boolean confirmNode) {
        Optional<NamedCharge> whole = named(charges, typed);
        if (whole.isPresent() || confirmNode || !typed.toLowerCase(Locale.ROOT).endsWith(TRAILING_CONFIRM)) {
            return whole.map(charge -> new ChargeMatch(charge, confirmNode));
        }
        return named(charges, typed.substring(0, typed.length() - TRAILING_CONFIRM.length()).trim())
                .map(charge -> new ChargeMatch(charge, true));
    }

    /** Says what deleting the charge would take off, and how to confirm it. */
    private static void preview(
            @NotNull AdminHost plugin,
            @NotNull CommandSender sender,
            @NotNull String playerArg,
            @NotNull CriminalRecord record,
            @NotNull CaseRecordEraser eraser,
            @NotNull NamedCharge named) {
        WantedLevelHistoryEntryDto charge = named.charge();
        CaseRecordEraser.Preview preview = eraser.previewCharge(record, charge.changeUuid());
        Messages.send(sender, MessageKeys.ADMIN_WANTED_CHARGE_DELETE_PREVIEW,
                Messages.value("player", playerArg),
                Messages.value("reason", named.name()),
                Messages.value("points", pointsOf(charge)),
                Messages.value("date", DisplayValues.since(charge.changedAtEpochMs())),
                Messages.value("jailings", String.valueOf(preview.jailings())),
                Messages.value("released", String.valueOf(preview.released())));
        if (preview.fineCents() > 0L) {
            Messages.send(sender, MessageKeys.ADMIN_WANTED_CHARGE_DELETE_FINES,
                    Messages.value("amount", Cents.format(plugin.payoutService(), preview.fineCents())));
        }
        preview.keptJailings().forEach(kept -> sendKeptJailing(sender, kept.jailedAtEpochMs(), kept.minutesRemoved()));
        Messages.send(sender, MessageKeys.ADMIN_WANTED_CHARGE_DELETE_CONFIRM_HINT,
                Messages.value("reason", named.name()));
    }

    /** Deletes the charge as if it had never been filed, and says what went with it. */
    private static void delete(
            @NotNull CommandSender sender,
            @NotNull String playerArg,
            @NotNull CriminalRecord record,
            @NotNull CaseRecordEraser eraser,
            @NotNull NamedCharge named) {
        int oldLevel = record.wantedLevel();
        CaseRecordEraser.Outcome outcome = eraser.eraseCharge(record, named.charge().changeUuid());
        int newLevel = record.wantedLevel();

        Messages.send(sender, MessageKeys.ADMIN_WANTED_CHARGE_DELETED,
                Messages.value("player", playerArg),
                Messages.value("reason", named.name()),
                Messages.value("from", String.valueOf(oldLevel)),
                Messages.value("to", String.valueOf(newLevel)),
                Messages.value("jailings", String.valueOf(outcome.jailings())),
                Messages.value("released", String.valueOf(outcome.released())));
        for (CaseRecordEraser.KeptJailingReport kept : outcome.kept()) {
            sendKeptJailing(sender, kept.jailedAtEpochMs(), kept.minutesRemoved());
            if (kept.reasonsNotFound() > 0) {
                Messages.send(sender, MessageKeys.ADMIN_WANTED_KEPT_JAILING_REASON_NOT_FOUND,
                        Messages.value("date", DisplayValues.dateTime(kept.jailedAtEpochMs())));
            }
        }
    }

    private static int clear(@NotNull AdminHost plugin, @NotNull CommandContext<CommandSourceStack> context) {
        CommandSender sender = CommandArguments.sender(context);
        String playerArg = CommandArguments.string(context, PLAYER);

        String actor = Actors.identifier(sender);
        withRecord(plugin, sender, playerArg, record -> {
            int oldLevel = record.wantedLevel();
            record.release(actor, StaffReasons.WANTED_CLEARED);
            reportLevel(plugin, sender, record, playerArg, oldLevel);
        });
        return Command.SINGLE_SUCCESS;
    }

    /**
     * What a charge's list line and its tab-completion tooltip resolve, so the two cannot describe
     * the same charge differently.
     */
    private static TagResolver @NotNull [] chargeValues(
            @NotNull NamedCharge named, int minutesPerUntimedPoint, @NotNull PayoutService payouts) {
        WantedLevelHistoryEntryDto charge = named.charge();
        return new TagResolver[] {
                Messages.value("reason", named.name()),
                Messages.value("points", pointsOf(charge)),
                Messages.value("sentence", DurationUtil.format(TimeUnit.MINUTES.toMillis(
                        WantedChargeLedger.sentenceMinutesOf(charge, minutesPerUntimedPoint)))),
                Messages.value("fine", Cents.format(payouts, WantedChargeLedger.fineCentsOf(charge))),
                Messages.value("date", DisplayValues.since(charge.changedAtEpochMs()))
        };
    }

    private static void sendKeptJailing(@NotNull CommandSender sender, long jailedAt, long minutes) {
        Messages.send(sender, MessageKeys.ADMIN_WANTED_KEPT_JAILING,
                Messages.value("date", DisplayValues.dateTime(jailedAt)),
                Messages.value("minutes", String.valueOf(minutes)));
    }

    private static @NotNull String reasonOf(@NotNull WantedLevelHistoryEntryDto charge) {
        return charge.reason().filter(reason -> !reason.isBlank()).map(String::trim).orElse("No reason recorded");
    }

    private static @NotNull String pointsOf(@NotNull WantedLevelHistoryEntryDto charge) {
        return String.valueOf(charge.newWantedLevel() - charge.previousWantedLevel());
    }

    private static int minutesPerUntimedPoint(@NotNull AdminHost plugin) {
        return WantedChargeLedger.minutesPerUntimedPoint(
                () -> plugin.jailMenuConfigProvider().jailConfirmMenuConfig());
    }

    private static void reportLevel(
            @NotNull AdminHost plugin,
            @NotNull CommandSender sender,
            @NotNull CriminalRecord record,
            @NotNull String playerName,
            int oldLevel) {
        int newLevel = record.wantedLevel();
        plugin.playerRecordManager().saveCriminalRecord(record)
                .thenRun(() -> Messages.send(sender, MessageKeys.ADMIN_WANTED_LEVEL_UPDATED,
                        Messages.value("player", playerName),
                        Messages.value("from", String.valueOf(oldLevel)),
                        Messages.value("to", String.valueOf(newLevel))))
                .exceptionally(ex -> {
                    saveFailed(sender, ex);
                    return null;
                });
    }

    private static void saveFailed(@NotNull CommandSender sender, @NotNull Throwable throwable) {
        Messages.send(sender, MessageKeys.ADMIN_WANTED_SAVE_FAILED, Messages.value("error", Failures.messageOf(throwable)));
    }

    /**
     * Resolves the player and loads their record, then runs the action on the main thread: every
     * wanted mutation fires {@code WantedLevelChangedEvent}, a synchronous Bukkit event, and an
     * erasure can release and teleport a prisoner.
     */
    private static void withRecord(
            @NotNull AdminHost plugin,
            @NotNull CommandSender sender,
            @NotNull String playerArg,
            @NotNull Consumer<CriminalRecord> action) {
        CommandPlayers.withTarget(plugin, sender, playerArg, MessageKeys.COMMON_PLAYER_LOOKUP_FAILED, target ->
                plugin.playerRecordManager().getOrCreateCriminalRecord(target.uniqueIdentifier())
                        .thenAccept(record -> plugin.plugin().getServer().getScheduler().runTask(plugin.plugin(), () -> action.accept(record)))
                        .exceptionally(ex -> {
                            Messages.send(sender, MessageKeys.ADMIN_WANTED_RECORD_LOAD_FAILED,
                                    Messages.value("error", Failures.messageOf(ex)));
                            return null;
                        }));
    }
}
