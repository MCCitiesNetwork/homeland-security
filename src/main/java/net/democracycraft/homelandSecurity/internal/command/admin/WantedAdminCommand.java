package net.democracycraft.homelandSecurity.internal.command.admin;

import io.papermc.paper.command.brigadier.MessageComponentSerializer;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.data.record.WantedLevelHistoryEntryDto;
import net.democracycraft.homelandSecurity.api.gameplay.record.CriminalRecord;
import net.democracycraft.homelandSecurity.api.service.PayoutService;
import net.democracycraft.homelandSecurity.api.util.DisplayValues;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.democracycraft.homelandSecurity.internal.command.CommandPlayers;
import net.democracycraft.homelandSecurity.internal.command.HomelandSecurityCommandBean;
import net.democracycraft.homelandSecurity.internal.gameplay.jail.WantedChargeLedger;
import net.democracycraft.homelandSecurity.internal.gameplay.record.CaseRecordEraser;
import net.democracycraft.homelandSecurity.internal.service.Cents;
import net.democracycraft.homelandSecurity.internal.util.DurationUtil;
import net.democracycraft.homelandSecurity.internal.util.PlayerTargetResolver;
import net.democracycraft.homelandSecurity.internal.util.message.MessageKeys;
import net.democracycraft.homelandSecurity.internal.util.message.Messages;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.incendo.cloud.Command;
import org.incendo.cloud.brigadier.suggestion.TooltipSuggestion;
import org.incendo.cloud.context.CommandContext;
import org.incendo.cloud.description.Description;
import org.incendo.cloud.paper.util.sender.Source;
import org.incendo.cloud.parser.flag.CommandFlag;
import org.incendo.cloud.parser.standard.LongParser;
import org.incendo.cloud.parser.standard.IntegerParser;
import org.incendo.cloud.parser.standard.StringParser;
import org.incendo.cloud.suggestion.Suggestion;
import org.incendo.cloud.suggestion.SuggestionProvider;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * {@code /hs admin wanted <player> ...} - files, deletes and clears wanted charges.
 * <ul>
 *   <li>{@code add <points> <minutes> [reason] [--fine <amount>]} files a charge, the fine in whole
 *       units of money. The minutes are
 *       required: a charge with no time of its own is priced at the jail dialog's
 *       minutes-per-wanted-point, which is there for charges filed before charges had time, not for
 *       new ones. The fine is optional and levied when the player is jailed for the charge; the
 *       reason stops where the flag starts, so it can go anywhere after the minutes.</li>
 *   <li>{@code delete} lists every charge on the record by reason; {@code delete <reason>} says what
 *       deleting that one would take, and {@code delete <reason> confirm} - or
 *       {@code delete confirm <reason>} - deletes it as if it had never been filed. The reason
 *       tab-completes, with the charge's points, time and date in its tooltip.</li>
 *   <li>{@code clear} takes the level to zero, which settles every outstanding charge.</li>
 * </ul>
 * A delete leaves no trace, which is the difference from the Remove Charge button on the wanted
 * history screen: that one files a removal under a reason, and is what officers get. A deleted charge
 * takes with it whatever it alone led to - a jailing that answered only for it, that jailing's
 * release and escape - and a jailing it shared with other charges stays, with the charge's reason and
 * minutes taken out of it. That is {@link CaseRecordEraser}, the same rule a deleted case goes by.
 * <p>
 * There is no {@code set}. The level is made of charges and a sentence is added up from their time,
 * so a bare number cannot say which charge it came from.
 */
public record WantedAdminCommand(@NotNull HomelandSecurity plugin) implements HomelandSecurityCommandBean {

    private static final String PLAYER = "player";
    private static final String POINTS = "points";
    private static final String MINUTES = "minutes";
    private static final String CHARGE = "charge";
    private static final String REASON = "reason";
    private static final String FINE = "fine";

    private static final String DEFAULT_ADD_REASON = "Admin wanted add";

    /** The confirm typed after a reason rather than before it, space included. */
    private static final String TRAILING_CONFIRM = " confirm";

    public WantedAdminCommand {
        Objects.requireNonNull(plugin, "plugin");
    }

    @Override
    public @NotNull List<Command<? extends Source>> commands(@NotNull Command.Builder<Source> builder) {
        Command.Builder<Source> wanted = builder
                .literal("admin")
                .literal("wanted")
                .permission(HomelandSecurityPermission.ADMIN_TOOLS.getPermission())
                // A plain string rather than OfflinePlayerParser: the target may be offline or
                // never seen here, and PlayerTargetResolver reaches Mojang for it off the main
                // thread, where the Bukkit parser would block the server to do the same lookup.
                .required(PLAYER, StringParser.stringParser(), CommandPlayers.onlineNames());

        return List.of(
                wanted.literal("add")
                        .commandDescription(Description.of("Files a wanted charge on a player"))
                        // Unbounded, because an amount out of range is a rule of the wanted system
                        // with its own message, not a malformed argument.
                        .required(POINTS, IntegerParser.integerParser())
                        .required(MINUTES, IntegerParser.integerParser())
                        // Last, because it is free text and takes the rest of the line. It is what the
                        // charge reads as on the wanted history, the delete list and the next jailing.
                        // It yields to flags, so "--fine 500" is read as the fine and not as the end
                        // of the reason.
                        .optional(REASON, StringParser.greedyFlagYieldingStringParser())
                        // Whole units, as the charge dialog's slider gives them.
                        .flag(CommandFlag.<Source>builder(FINE).withComponent(LongParser.<Source>longParser(0)))
                        .handler(this::add)
                        .build(),
                wanted.literal("delete")
                        .commandDescription(Description.of("Lists every charge on a player's record"))
                        .handler(this::listCharges)
                        .build(),
                // The charge is named by its reason, which has spaces and so has to come last. The
                // confirm therefore goes in front of it, on a node of its own: there is still no path
                // from the preview to the deletion without typing the word.
                wanted.literal("delete")
                        .required(CHARGE, StringParser.greedyStringParser(), chargeSuggestions())
                        .commandDescription(Description.of("Shows what deleting one charge would erase"))
                        .handler(context -> deleteCharge(context, false))
                        .build(),
                wanted.literal("delete")
                        .literal("confirm")
                        .required(CHARGE, StringParser.greedyStringParser(), chargeSuggestions())
                        .commandDescription(Description.of("Deletes one charge as if it had never been filed"))
                        .handler(context -> deleteCharge(context, true))
                        .build(),
                wanted.literal("clear")
                        .commandDescription(Description.of("Clears a player's wanted level, settling every outstanding charge"))
                        .handler(this::clear)
                        .build());
    }

    private void add(@NotNull CommandContext<Source> context) {
        CommandSender sender = context.sender().source();
        String playerArg = context.get(PLAYER);
        int points = context.get(POINTS);
        int minutes = context.get(MINUTES);
        String reason = context.<String>optional(REASON).orElse(DEFAULT_ADD_REASON);
        long fineCents = Cents.ofWholeUnits(context.flags().<Long>getValue(FINE).orElse(0L));

        if (points < 1) {
            Messages.send(sender, MessageKeys.ADMIN_WANTED_POINTS_TOO_LOW);
            return;
        }
        if (minutes < 0) {
            Messages.send(sender, MessageKeys.ADMIN_WANTED_MINUTES_NEGATIVE);
            return;
        }

        String actor = actorIdentifier(sender);
        withRecord(sender, playerArg, record -> {
            int oldLevel = record.getWantedLevel();
            record.recordWantedLevelChange(actor, reason, null, points, null, minutes, fineCents);
            reportLevel(sender, record, playerArg, oldLevel);
        });
    }

    private void listCharges(@NotNull CommandContext<Source> context) {
        CommandSender sender = context.sender().source();
        String playerArg = context.get(PLAYER);

        withRecord(sender, playerArg, record -> {
            List<NamedCharge> charges = namedCharges(record);
            if (charges.isEmpty()) {
                Messages.send(sender, MessageKeys.ADMIN_WANTED_NO_CHARGES, Messages.value("player", playerArg));
                return;
            }

            int minutesPerUntimedPoint = minutesPerUntimedPoint();
            Messages.send(sender, MessageKeys.ADMIN_WANTED_CHARGES_HEADER, Messages.value("player", playerArg));
            for (NamedCharge charge : charges) {
                Messages.send(sender, MessageKeys.ADMIN_WANTED_CHARGE_LINE, chargeValues(charge, minutesPerUntimedPoint, plugin.getPayoutService()));
            }
        });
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
        List<WantedLevelHistoryEntryDto> charges = record.getWantedLevelHistory().stream()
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
            if (totals.get(key) > 1) {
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
    private @NotNull SuggestionProvider<Source> chargeSuggestions() {
        return (context, input) -> {
            UUID playerId = knownPlayerId(context.get(PLAYER));
            if (playerId == null) {
                return CompletableFuture.completedFuture(List.<Suggestion>of());
            }

            String typed = input.remainingInput().toLowerCase(Locale.ROOT);
            try {
                return plugin.getPlayerRecordManager().findCriminalRecord(playerId)
                        .thenApply(record -> record.map(found -> chargeSuggestionsFor(found, typed)).orElse(List.of()))
                        .exceptionally(_ -> List.of());
            } catch (IllegalStateException recordsNotReady) {
                return CompletableFuture.completedFuture(List.<Suggestion>of());
            }
        };
    }

    private @NotNull List<Suggestion> chargeSuggestionsFor(@NotNull CriminalRecord record, @NotNull String typed) {
        int minutesPerUntimedPoint = minutesPerUntimedPoint();

        List<Suggestion> suggestions = new ArrayList<>();
        for (NamedCharge charge : namedCharges(record)) {
            if (!charge.name().toLowerCase(Locale.ROOT).startsWith(typed)) {
                continue;
            }
            Component tooltip = Messages.of(MessageKeys.ADMIN_WANTED_CHARGE_TOOLTIP,
                    chargeValues(charge, minutesPerUntimedPoint, plugin.getPayoutService()));
            suggestions.add(TooltipSuggestion.suggestion(charge.name(), MessageComponentSerializer.message().serialize(tooltip)));
        }
        return suggestions;
    }

    private @Nullable UUID knownPlayerId(@NotNull String name) {
        Player online = plugin.getServer().getPlayerExact(name);
        if (online != null) {
            return online.getUniqueId();
        }
        OfflinePlayer cached = plugin.getServer().getOfflinePlayerIfCached(name);
        return cached != null ? cached.getUniqueId() : null;
    }

    /**
     * Previews or deletes the charge named by its reason. The name is matched whole, ignoring case,
     * so a partial reason never picks a charge on its own.
     */
    private void deleteCharge(@NotNull CommandContext<Source> context, boolean confirmNode) {
        CommandSender sender = context.sender().source();
        String playerArg = context.get(PLAYER);
        String typed = context.<String>get(CHARGE).trim();

        withRecord(sender, playerArg, record -> {
            List<NamedCharge> charges = namedCharges(record);
            Optional<NamedCharge> match = named(charges, typed);
            boolean confirmed = confirmNode;

            // The reason takes the rest of the line, so "delete <reason> confirm" - the order a case
            // delete uses - arrives here as a reason ending in the word. A charge really named that
            // way is matched whole above first, so this only reads the word as the confirm when
            // nothing else could have been meant.
            if (match.isEmpty() && !confirmNode && typed.toLowerCase(Locale.ROOT).endsWith(TRAILING_CONFIRM)) {
                match = named(charges, typed.substring(0, typed.length() - TRAILING_CONFIRM.length()).trim());
                confirmed = match.isPresent();
            }

            if (match.isEmpty()) {
                Messages.send(sender, MessageKeys.ADMIN_WANTED_CHARGE_NOT_FOUND,
                        Messages.value("player", playerArg),
                        Messages.value("reason", typed));
                return;
            }

            Optional<CaseRecordEraser> eraser = CaseRecordEraser.of(plugin);
            if (eraser.isEmpty()) {
                Messages.send(sender, MessageKeys.ADMIN_WANTED_ERASER_UNAVAILABLE);
                return;
            }

            NamedCharge named = match.get();
            WantedLevelHistoryEntryDto charge = named.charge();

            if (!confirmed) {
                CaseRecordEraser.Preview preview = eraser.get().previewCharge(record, charge.changeUuid());
                Messages.send(sender, MessageKeys.ADMIN_WANTED_CHARGE_DELETE_PREVIEW,
                        Messages.value("player", playerArg),
                        Messages.value("reason", named.name()),
                        Messages.value("points", pointsOf(charge)),
                        Messages.value("date", DisplayValues.since(charge.changedAtEpochMs())),
                        Messages.value("jailings", String.valueOf(preview.jailings())),
                        Messages.value("released", String.valueOf(preview.released())));
                if (preview.fineCents() > 0L) {
                    Messages.send(sender, MessageKeys.ADMIN_WANTED_CHARGE_DELETE_FINES,
                            Messages.value("amount", Cents.format(plugin.getPayoutService(), preview.fineCents())));
                }
                for (var plan : preview.plans()) {
                    for (var kept : plan.keptJailings()) {
                        sendKeptJailing(sender, kept.jailing().eventAtEpochMs(), kept.minutesToRemove());
                    }
                }
                Messages.send(sender, MessageKeys.ADMIN_WANTED_CHARGE_DELETE_CONFIRM_HINT,
                        Messages.value("reason", named.name()));
                return;
            }

            int oldLevel = record.getWantedLevel();
            CaseRecordEraser.Outcome outcome = eraser.get().eraseCharge(record, charge.changeUuid());
            int newLevel = record.getWantedLevel();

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
        });
    }

    private void clear(@NotNull CommandContext<Source> context) {
        CommandSender sender = context.sender().source();
        String playerArg = context.get(PLAYER);

        String actor = actorIdentifier(sender);
        withRecord(sender, playerArg, record -> {
            int oldLevel = record.getWantedLevel();
            record.release(actor, "Admin wanted clear");
            reportLevel(sender, record, playerArg, oldLevel);
        });
    }

    /**
     * What a charge's list line and its tab-completion tooltip resolve, so the two cannot describe
     * the same charge differently.
     */
    private static @NotNull TagResolver[] chargeValues(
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
        String reason = charge.reason();
        return reason != null && !reason.isBlank() ? reason.trim() : "No reason recorded";
    }

    private static @NotNull String pointsOf(@NotNull WantedLevelHistoryEntryDto charge) {
        return String.valueOf(charge.newWantedLevel() - charge.previousWantedLevel());
    }

    private int minutesPerUntimedPoint() {
        return WantedChargeLedger.minutesPerUntimedPoint(
                () -> plugin.getJailMenuConfigProvider().getJailConfirmMenuConfig());
    }

    private void reportLevel(@NotNull CommandSender sender, @NotNull CriminalRecord record, @NotNull String playerName, int oldLevel) {
        int newLevel = record.getWantedLevel();
        plugin.getPlayerRecordManager().saveCriminalRecord(record)
                .thenRun(() -> Messages.send(sender, MessageKeys.ADMIN_WANTED_LEVEL_UPDATED,
                        Messages.value("player", playerName),
                        Messages.value("from", String.valueOf(oldLevel)),
                        Messages.value("to", String.valueOf(newLevel))))
                .exceptionally(ex -> saveFailed(sender, ex));
    }

    private static @Nullable Void saveFailed(@NotNull CommandSender sender, @NotNull Throwable throwable) {
        Messages.send(sender, MessageKeys.ADMIN_WANTED_SAVE_FAILED, Messages.value("error", throwable.getMessage()));
        return null;
    }

    /**
     * Resolves the player and loads their record, then runs the action on the main thread: every
     * wanted mutation fires {@code WantedLevelChangedEvent}, a synchronous Bukkit event, and an
     * erasure can release and teleport a prisoner.
     */
    private void withRecord(@NotNull CommandSender sender, @NotNull String playerArg, @NotNull Consumer<CriminalRecord> action) {
        resolvePlayerUuid(playerArg).thenAccept(uuid -> {
            if (uuid == null) {
                Messages.send(sender, MessageKeys.COMMON_PLAYER_NOT_FOUND, Messages.value("player", playerArg));
                return;
            }

            plugin.getPlayerRecordManager().getOrCreateCriminalRecord(uuid)
                    .thenAccept(record -> plugin.getServer().getScheduler().runTask(plugin, () -> action.accept(record)))
                    .exceptionally(ex -> {
                        Messages.send(sender, MessageKeys.ADMIN_WANTED_RECORD_LOAD_FAILED, Messages.value("error", ex.getMessage()));
                        return null;
                    });
        }).exceptionally(ex -> {
            Messages.send(sender, MessageKeys.COMMON_PLAYER_LOOKUP_FAILED, Messages.value("error", ex.getMessage()));
            return null;
        });
    }

    private static @NotNull String actorIdentifier(@NotNull CommandSender sender) {
        return sender instanceof Player playerSender
                ? "player:" + playerSender.getName()
                : "admin:console";
    }

    private @NotNull CompletableFuture<UUID> resolvePlayerUuid(@NotNull String playerArg) {
        return PlayerTargetResolver.resolve(plugin, playerArg)
                .thenApply(target -> target != null ? target.uniqueIdentifier() : null);
    }
}
