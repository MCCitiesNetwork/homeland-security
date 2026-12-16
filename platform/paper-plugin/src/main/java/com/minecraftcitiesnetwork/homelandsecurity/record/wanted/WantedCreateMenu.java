package com.minecraftcitiesnetwork.homelandsecurity.record.wanted;

import com.minecraftcitiesnetwork.homelandsecurity.api.permission.HomelandSecurityPermission;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.CriminalRecord;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.WantedLevelChange;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.DialogStyle;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenText;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.form.Parsed;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.form.TypedAmounts;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.ButtonRole;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.ConfirmScreen;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.MenuDialogs;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.StatusLine;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.MenuNavigator;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.NavigableMenu;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.Pending;
import com.minecraftcitiesnetwork.homelandsecurity.fine.Cents;
import com.minecraftcitiesnetwork.homelandsecurity.fine.FineDebts;
import com.minecraftcitiesnetwork.homelandsecurity.jail.JailTimeLimit;
import com.minecraftcitiesnetwork.homelandsecurity.profile.PlayerTargetResolver;
import com.minecraftcitiesnetwork.homelandsecurity.record.RecordHost;
import com.minecraftcitiesnetwork.homelandsecurity.record.file.PlayerFileMenu;
import com.minecraftcitiesnetwork.homelandsecurity.text.MessageKeys;
import com.minecraftcitiesnetwork.homelandsecurity.text.Messages;
import com.minecraftcitiesnetwork.homelandsecurity.util.Actors;
import com.minecraftcitiesnetwork.homelandsecurity.util.DurationUtil;
import com.minecraftcitiesnetwork.homelandsecurity.util.Failures;
import io.papermc.paper.dialog.DialogResponseView;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import io.papermc.paper.registry.data.dialog.input.TextDialogInput;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;

/**
 * Files wanted points by hand: {@code /wanted create <player>}.
 * <p>
 * Asks for a reason, a victim, the jail time the charge adds to the next sentence and its fine.
 * Every charge filed here is one wanted point. The fine is levied when the player is jailed for the
 * charge, not now. The victim is typed as a name or a UUID and is resolved to a real account before
 * anything is written.
 * <p>
 * A value the form cannot use shows the form again with what was typed and a line naming the
 * field. The change goes through {@link CriminalRecord#recordWantedLevelChange}, the single wanted
 * mutation path.
 */
public class WantedCreateMenu extends ConfirmScreen {

    private static final @NotNull String REASON_INPUT = "wanted_reason";
    private static final @NotNull String VICTIM_INPUT = "wanted_victim";
    private static final @NotNull String JAIL_TIME_INPUT = "wanted_jail_time";
    private static final @NotNull String FINE_INPUT = "wanted_fine";

    /**
     * What every hand-filed charge adds to the wanted level. How serious the charge is lives in its
     * jail time, which the officer sets.
     */
    private static final int POINTS_PER_CHARGE = 1;

    /** This feature's view of the plugin, beside the base class's, which keeps only what every confirmation needs. */
    private final @NotNull RecordHost recordHost;

    /**
     * What the form's boxes hold.
     *
     * @param reason   the reason box
     * @param victim   the victim box
     * @param jailTime the jail time box
     * @param fine     the fine box
     */
    private record Typed(@NotNull String reason, @NotNull String victim, @NotNull String jailTime, @NotNull String fine) {

        static @NotNull Typed from(@NotNull DialogResponseView response, @NotNull WantedCreateMenuSettings settings) {
            return new Typed(MenuDialogs.typed(response, REASON_INPUT, settings.reasonInputMaxLength()),
                    MenuDialogs.typed(response, VICTIM_INPUT, settings.victimInputMaxLength()),
                    MenuDialogs.typed(response, JAIL_TIME_INPUT,
                            TypedAmounts.readLength(WantedCreateMenuSettings.AMOUNT_MAX_LENGTH)),
                    MenuDialogs.typed(response, FINE_INPUT,
                            TypedAmounts.readLength(WantedCreateMenuSettings.AMOUNT_MAX_LENGTH)));
        }
    }

    private final @NotNull UUID targetUniqueIdentifier;
    private final @NotNull String targetName;
    private final @NotNull Map<String, String> placeholders;
    private final @NotNull ScreenText<WantedCreateMenuSettings> text;

    /**
     * What the boxes hold. A refusal shows the form again through {@link #reopen()}, so what was
     * typed on the click is kept here first.
     */
    private @NotNull Typed typed;

    private WantedCreateMenu(
            @NotNull RecordHost plugin,
            @NotNull UUID targetUniqueIdentifier,
            @NotNull String targetName,
            @NotNull Map<String, String> placeholders,
            @NotNull Typed typed
    ) {
        super(plugin);
        this.recordHost = plugin;
        this.targetUniqueIdentifier = targetUniqueIdentifier;
        this.targetName = targetName;
        this.placeholders = Map.copyOf(placeholders);
        this.text = new ScreenText<>(plugin.wantedCreateMenuConfig(), placeholders);
        this.typed = typed;
    }

    /** The form with its boxes as the config starts them. */
    private WantedCreateMenu(
            @NotNull RecordHost plugin,
            @NotNull UUID targetUniqueIdentifier,
            @NotNull String targetName,
            @NotNull Map<String, String> placeholders
    ) {
        this(plugin, targetUniqueIdentifier, targetName, placeholders, initialTyped(plugin));
    }

    private static @NotNull Typed initialTyped(@NotNull RecordHost plugin) {
        WantedCreateMenuSettings settings = plugin.wantedCreateMenuConfig();
        return new Typed("", "", settings.jailTimeInitial(), settings.fineInitial());
    }

    /**
     * Opens the form where {@code placement} says: the start of a fresh trail for the command, on top
     * of the player file for staff.
     *
     * @param officer    who is filing the charges
     * @param targetId   who the charges are for
     * @param targetName their name
     */
    public static void open(@NotNull Player officer, @NotNull RecordHost plugin,
                            @NotNull UUID targetId, @NotNull String targetName,
                            @NotNull MenuNavigator.Placement placement) {
        Map<String, String> placeholders = Map.of(
                "%player_name%", targetName,
                "%officer_name%", officer.getName());
        MenuNavigator.show(plugin, officer, placement,
                Pending.now(new WantedCreateMenu(plugin, targetId, targetName, placeholders)));
    }

    /** Filing a charge needs {@code wanted.create}, which can go while the form sits open. */
    @Override
    public boolean permitted(@NotNull Player player) {
        return HomelandSecurityPermission.WANTED_CREATE.has(player);
    }

    @Override
    public @NotNull NavigableMenu reopen() {
        return new WantedCreateMenu(recordHost, targetUniqueIdentifier, targetName, placeholders, typed);
    }

    @Override
    protected @NotNull ScreenText<?> text() {
        return text;
    }

    @Override
    protected @NotNull List<? extends DialogBody> details(@NotNull DialogStyle style) {
        return List.of(MenuDialogs.text(style, text.text(text.settings().infoTextMiniMessage())));
    }

    @Override
    protected @NotNull ButtonRole role() {
        return ButtonRole.ACTION;
    }

    @Override
    protected @NotNull Component confirmLabel() {
        return text.text(text.settings().fileLabel());
    }

    /**
     * Drawn for nobody in particular, as tests and the wiring check draw it, the jail time box's label
     * names no limit. An officer is always shown {@link #inputs(DialogStyle, Player)}.
     */
    @Override
    protected @NotNull List<? extends DialogInput> inputs(@NotNull DialogStyle style) {
        return inputs(style, JailTimeLimit.NONE);
    }

    /** Drawn for an officer, the jail time box's label names the longest they may give one point. */
    @Override
    protected @NotNull List<? extends DialogInput> inputs(@NotNull DialogStyle style, @NotNull Player viewer) {
        return inputs(style, limitFor(viewer));
    }

    /**
     * The longest jail time {@code officer} may give one wanted point, read each time so {@code /hs reload}
     * lands. Never less than {@code jail-time-initial}, which the box starts with: a form never refuses
     * what it put in the box.
     */
    private @NotNull JailTimeLimit limitFor(@NotNull Player officer) {
        JailTimeLimit limit = JailTimeLimit.of(recordHost.jailingConfig(), officer::hasPermission);
        if (TypedAmounts.duration(text.settings().jailTimeInitial()) instanceof Parsed.Ok<Duration>(Duration initial)) {
            return limit.coveringCharges(Math.ceilDiv(initial.toSeconds(), TimeUnit.MINUTES.toSeconds(1)));
        }
        return limit;
    }

    private @NotNull List<? extends DialogInput> inputs(@NotNull DialogStyle style, @NotNull JailTimeLimit limit) {
        WantedCreateMenuSettings settings = text.settings();
        Component jailTimeLabel = limit.isCapped()
                ? text.text(settings.jailTimeCappedLabel(), limit.placeholders())
                : text.text(settings.jailTimeLabel());
        return List.of(
                MenuDialogs.textBox(style, REASON_INPUT, text.text(settings.reasonLabelMiniMessage()),
                        typed.reason(), settings.reasonInputMaxLength(),
                        TextDialogInput.MultilineOptions.create(settings.reasonInputLines(), settings.reasonInputHeight())),
                MenuDialogs.textBox(style, VICTIM_INPUT, text.text(settings.victimLabelMiniMessage()),
                        typed.victim(), settings.victimInputMaxLength()),
                MenuDialogs.textBox(style, JAIL_TIME_INPUT, jailTimeLabel,
                        typed.jailTime(), WantedCreateMenuSettings.AMOUNT_MAX_LENGTH),
                MenuDialogs.textBox(style, FINE_INPUT, text.text(settings.fineLabel()),
                        typed.fine(), WantedCreateMenuSettings.AMOUNT_MAX_LENGTH));
    }

    /** Shows the form again with what was typed, and a red line at the top. */
    private @NotNull Outcome refusal(@NotNull Component error) {
        return Outcome.refused(StatusLine.error(error));
    }

    @Override
    protected @NotNull CompletableFuture<Outcome> act(
            @NotNull Player officer, @NotNull DialogResponseView response) {
        // Free text typed by an officer. A placeholder binds its value as literal text, so it cannot
        // be read as MiniMessage wherever it is shown later.
        typed = Typed.from(response, text.settings());
        WantedCreateMenuSettings settings = text.settings();
        JailTimeLimit limit = limitFor(officer);
        return switch (WantedChargeForm.check(typed.reason(), typed.victim(), typed.jailTime(), typed.fine(),
                limit.longest())) {
            case WantedChargeForm.Refused(WantedChargeForm.Field field) -> CompletableFuture.completedFuture(
                    refusal(text.text(switch (field) {
                        case REASON -> settings.missingReasonStatus();
                        case VICTIM -> settings.missingVictimStatus();
                        case JAIL_TIME -> settings.jailTimeRefusedResult();
                        case FINE -> settings.fineRefusedStatus();
                    }, Map.of(), limit.tags())));
            case WantedChargeForm.Ready ready -> resolveVictim(officer, ready);
        };
    }

    /**
     * Resolves the victim before anything is written: an entry naming an account that does not exist
     * would sit in a criminal record looking like a fact. A name nobody owns is a red line on the form.
     * A lookup that fails or times out fails the action, which the engine logs and reports with its
     * action-failed line.
     */
    private @NotNull CompletableFuture<Outcome> resolveVictim(
            @NotNull Player officer, @NotNull WantedChargeForm.Ready ready) {
        return PlayerTargetResolver.resolve(recordHost::accountLookups, recordHost::homelandDatabase, ready.victim()).thenComposeAsync(victim -> victim
                .map(found -> file(officer, ready, found))
                .orElseGet(() -> refusal(text.text(text.settings().unknownVictimStatus(),
                        Map.of("%victim_name%", ready.victim()))).now()), mainThread(officer));
    }

    /**
     * Loads the record the charge is filed on. A record that cannot be loaded is a red line on the
     * form, not a "filed" line.
     */
    private @NotNull CompletableFuture<Outcome> file(
            @NotNull Player officer,
            @NotNull WantedChargeForm.Ready ready,
            @NotNull PlayerTargetResolver.ResolvedTarget victim
    ) {
        return recordHost.playerRecordManager().getOrCreateCriminalRecord(targetUniqueIdentifier)
                .handleAsync((record, failure) -> failure != null
                        ? refusal(text.text(text.settings().recordLoadFailedStatus())).now()
                        : write(officer, ready, victim, record), mainThread(officer))
                .thenCompose(Function.identity());
    }

    /**
     * Writes the charge through the single wanted mutation path, then answers from the save: a failed
     * save is a red line on the form. Runs on the main thread: the change fires
     * {@code WantedLevelChangedEvent}.
     */
    private @NotNull CompletableFuture<Outcome> write(
            @NotNull Player officer,
            @NotNull WantedChargeForm.Ready ready,
            @NotNull PlayerTargetResolver.ResolvedTarget victim,
            @NotNull CriminalRecord record
    ) {
        record.recordWantedLevelChange(WantedLevelChange.of(Actors.identifier(officer), POINTS_PER_CHARGE)
                .reason(ready.reason())
                // The name as the officer filed it, beside the account. The account's name is what
                // is shown; this is what is shown when that cannot be found, as for an account that
                // has never joined this server.
                .metadata(victim.name())
                .sentenceMinutes(ready.sentenceMinutes())
                .fineCents(ready.fineCents())
                .victim(victim.uniqueIdentifier())
                .build());
        return recordHost.playerRecordManager().saveCriminalRecord(record)
                // The charge is on the record either way, so a failed save lands like a filed one,
                // under the red line: the form, with File on it, would only file it a second time.
                .handleAsync((_, saveFailure) -> saveFailure == null
                                ? filed(officer, record, ready, victim)
                                : land(officer, record, StatusLine.error(Messages.withoutPrefix(
                                        MessageKeys.WANTED_ENTRY_SAVE_FAILED,
                                        Messages.value("error", Failures.messageOf(saveFailure))))),
                        mainThread(officer));
    }

    /**
     * Lands on the screen the form was opened from, with what was filed at the top. A form opened on
     * its own, by the command, lands on the player file or record of the player the charges were filed
     * against, as {@link PlayerFileMenu#fileOrRecord} picks, or on a fresh form for an officer that
     * screen would refuse.
     */
    private @NotNull Outcome filed(@NotNull Player officer, @NotNull CriminalRecord record,
                                   @NotNull WantedChargeForm.Ready ready,
                                   @NotNull PlayerTargetResolver.ResolvedTarget victim) {
        Map<String, String> filed = new HashMap<>();
        filed.put("%victim_name%", victim.name());
        filed.put("%amount%", String.valueOf(POINTS_PER_CHARGE));
        filed.put("%sentence%", DurationUtil.format(TimeUnit.MINUTES.toMillis(ready.sentenceMinutes())));
        filed.put("%fine%", Cents.format(recordHost.payoutService(), ready.fineCents()));
        filed.put("%wanted_level%", String.valueOf(record.wantedLevel()));

        return land(officer, record, filedLine(text, filed, ready.fineCents(), recordHost.findFineDebts()));
    }

    /**
     * The line filed charges land under. A fine no jailing will levy is said so here, as a warning,
     * to the officer who typed it: at the jailing it used to come to nothing without a word. Without
     * Treasury the fine is still levied and owed, and collected once Treasury runs, so that is a fine
     * filed like any other, and so is one typed before the debts are loaded.
     *
     * @param filed what the line names besides the screen's own placeholders
     * @param debts the fine debts, or empty while they are not loaded
     */
    static @NotNull StatusLine filedLine(@NotNull ScreenText<WantedCreateMenuSettings> text,
                                         @NotNull Map<String, String> filed, long fineCents,
                                         @NotNull Optional<FineDebts> debts) {
        boolean finesOff = fineCents > 0L && !debts.map(FineDebts::levies).orElse(true);
        return finesOff
                ? StatusLine.warn(text.text(text.settings().filedFinesOffResult(), filed))
                : StatusLine.ok(text.text(text.settings().filedStatus(), filed));
    }

    /** Lands where {@link #filed} does, under {@code line}. */
    private @NotNull Outcome land(@NotNull Player officer, @NotNull CriminalRecord record, @NotNull StatusLine line) {
        NavigableMenu landing = PlayerFileMenu.fileOrRecord(officer, recordHost, record, targetName);
        return Outcome.onto(line, _ -> true,
                () -> Pending.now(landing.permitted(officer)
                        ? landing
                        : new WantedCreateMenu(recordHost, targetUniqueIdentifier, targetName, placeholders)));
    }

}
