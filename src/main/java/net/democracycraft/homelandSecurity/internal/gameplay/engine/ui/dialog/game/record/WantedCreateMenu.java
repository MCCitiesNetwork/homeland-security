package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record;

import io.papermc.paper.dialog.DialogResponseView;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import io.papermc.paper.registry.data.dialog.input.TextDialogInput;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.record.CriminalRecord;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.DialogStyle;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenText;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record.WantedCreateMenuSettings;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.ButtonRole;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.ConfirmScreen;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.MenuDialogs;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.StatusLine;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.MenuNavigator;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.NavigableMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.Pending;
import net.democracycraft.homelandSecurity.internal.service.Cents;
import net.democracycraft.homelandSecurity.internal.util.Actors;
import net.democracycraft.homelandSecurity.internal.util.DurationUtil;
import net.democracycraft.homelandSecurity.internal.util.Failures;
import net.democracycraft.homelandSecurity.internal.util.PlayerTargetResolver;
import net.democracycraft.homelandSecurity.internal.util.message.MessageKeys;
import net.democracycraft.homelandSecurity.internal.util.message.Messages;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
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

    private static final String REASON_INPUT = "wanted_reason";
    private static final String VICTIM_INPUT = "wanted_victim";
    private static final String JAIL_TIME_INPUT = "wanted_jail_time";
    private static final String FINE_INPUT = "wanted_fine";

    /**
     * What every hand-filed charge adds to the wanted level. How serious the charge is lives in its
     * jail time, which the officer sets.
     */
    private static final int POINTS_PER_CHARGE = 1;

    /**
     * What the form's boxes hold.
     *
     * @param reason   the reason box
     * @param victim   the victim box
     * @param jailTime the jail time box
     * @param fine     the fine box
     */
    private record Typed(@NotNull String reason, @NotNull String victim, @NotNull String jailTime, @NotNull String fine) {

        static @NotNull Typed from(@NotNull DialogResponseView response) {
            return new Typed(MenuDialogs.typed(response, REASON_INPUT), MenuDialogs.typed(response, VICTIM_INPUT),
                    MenuDialogs.typed(response, JAIL_TIME_INPUT), MenuDialogs.typed(response, FINE_INPUT));
        }
    }

    private final @NotNull HomelandSecurity plugin;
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
            @NotNull HomelandSecurity plugin,
            @NotNull UUID targetUniqueIdentifier,
            @NotNull String targetName,
            @NotNull Map<String, String> placeholders,
            @Nullable Typed typed
    ) {
        super(plugin);
        this.plugin = plugin;
        this.targetUniqueIdentifier = targetUniqueIdentifier;
        this.targetName = targetName;
        this.placeholders = Map.copyOf(placeholders);
        this.text = new ScreenText<>(plugin.getWantedCreateMenuConfig(), placeholders);
        WantedCreateMenuSettings settings = text.settings();
        this.typed = typed != null ? typed : new Typed("", "", settings.jailTimeInitial(), settings.fineInitial());
    }

    /**
     * Opens the form where {@code placement} says: the start of a fresh trail for the command, on top
     * of the player file for staff.
     *
     * @param officer    who is filing the charges
     * @param targetId   who the charges are for
     * @param targetName their name
     */
    public static void open(@NotNull Player officer, @NotNull HomelandSecurity plugin,
                            @NotNull UUID targetId, @NotNull String targetName,
                            @NotNull MenuNavigator.Placement placement) {
        Map<String, String> placeholders = Map.of(
                "%player_name%", targetName,
                "%officer_name%", officer.getName());
        MenuNavigator.show(plugin, officer, placement,
                Pending.now(new WantedCreateMenu(plugin, targetId, targetName, placeholders, null)));
    }

    /** Filing a charge needs {@code wanted.create}, which can go while the form sits open. */
    @Override
    public boolean permitted(@NotNull Player player) {
        return HomelandSecurityPermission.WANTED_CREATE.has(player);
    }

    @Override
    public @NotNull NavigableMenu reopen() {
        return new WantedCreateMenu(plugin, targetUniqueIdentifier, targetName, placeholders, typed);
    }

    @Override
    protected @NotNull ScreenText<?> text() {
        return text;
    }

    @Override
    protected @NotNull List<? extends @Nullable DialogBody> details(@NotNull DialogStyle style) {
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

    @Override
    protected @NotNull List<? extends @Nullable DialogInput> inputs(@NotNull DialogStyle style) {
        WantedCreateMenuSettings settings = text.settings();
        return List.of(
                MenuDialogs.textBox(style, REASON_INPUT, text.text(settings.reasonLabelMiniMessage()),
                        typed.reason(), settings.reasonInputMaxLength(),
                        TextDialogInput.MultilineOptions.create(settings.reasonInputLines(), settings.reasonInputHeight())),
                MenuDialogs.textBox(style, VICTIM_INPUT, text.text(settings.victimLabelMiniMessage()),
                        typed.victim(), settings.victimInputMaxLength()),
                MenuDialogs.textBox(style, JAIL_TIME_INPUT, text.text(settings.jailTimeLabel()),
                        typed.jailTime(), WantedCreateMenuSettings.AMOUNT_MAX_LENGTH),
                MenuDialogs.textBox(style, FINE_INPUT, text.text(settings.fineLabel()),
                        typed.fine(), WantedCreateMenuSettings.AMOUNT_MAX_LENGTH));
    }

    /** Shows the form again with what was typed, and a red line at the top. */
    private @NotNull Outcome refusal(@NotNull Component error) {
        return Outcome.refused(StatusLine.error(error));
    }

    @Override
    protected @NotNull CompletableFuture<@Nullable Outcome> act(
            @NotNull Player officer, @NotNull DialogResponseView response) {
        // Free text typed by an officer. A placeholder binds its value as literal text, so it cannot
        // be read as MiniMessage wherever it is shown later.
        typed = Typed.from(response);
        WantedCreateMenuSettings settings = text.settings();
        return switch (WantedChargeForm.check(typed.reason(), typed.victim(), typed.jailTime(), typed.fine())) {
            case WantedChargeForm.Refused(WantedChargeForm.Field field) -> CompletableFuture.completedFuture(
                    refusal(text.text(switch (field) {
                        case REASON -> settings.missingReasonStatus();
                        case VICTIM -> settings.missingVictimStatus();
                        case JAIL_TIME -> settings.jailTimeRefusedStatus();
                        case FINE -> settings.fineRefusedStatus();
                    })));
            case WantedChargeForm.Ready ready -> resolveVictim(officer, ready);
        };
    }

    /**
     * Resolves the victim before anything is written: an entry naming an account that does not exist
     * would sit in a criminal record looking like a fact. A name nobody owns is a red line on the form.
     * A lookup that fails or times out fails the action, which the engine logs and reports with its
     * action-failed line.
     */
    private @NotNull CompletableFuture<@Nullable Outcome> resolveVictim(
            @NotNull Player officer, @NotNull WantedChargeForm.Ready ready) {
        return PlayerTargetResolver.resolve(plugin, ready.victim()).thenComposeAsync(victim -> victim == null
                ? refusal(text.text(text.settings().unknownVictimStatus(),
                        Map.of("%victim_name%", ready.victim()))).now()
                : file(officer, ready, victim), mainThread(officer));
    }

    /**
     * Loads the record the charge is filed on. A record that cannot be loaded is a red line on the
     * form, not a "filed" line.
     */
    private @NotNull CompletableFuture<@Nullable Outcome> file(
            @NotNull Player officer,
            @NotNull WantedChargeForm.Ready ready,
            @NotNull PlayerTargetResolver.ResolvedTarget victim
    ) {
        return plugin.getPlayerRecordManager().getOrCreateCriminalRecord(targetUniqueIdentifier)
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
    private @NotNull CompletableFuture<@Nullable Outcome> write(
            @NotNull Player officer,
            @NotNull WantedChargeForm.Ready ready,
            @NotNull PlayerTargetResolver.ResolvedTarget victim,
            @NotNull CriminalRecord record
    ) {
        record.recordWantedLevelChange(
                Actors.identifier(officer),
                ready.reason(),
                null,
                POINTS_PER_CHARGE,
                victimNote(victim.name()),
                ready.sentenceMinutes(),
                ready.fineCents()
        );
        return plugin.getPlayerRecordManager().saveCriminalRecord(record)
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
        filed.put("%fine%", Cents.format(plugin.getPayoutService(), ready.fineCents()));
        filed.put("%wanted_level%", String.valueOf(record.getWantedLevel()));

        return land(officer, record, StatusLine.ok(text.text(text.settings().filedStatus(), filed)));
    }

    /** Lands where {@link #filed} does, under {@code line}. */
    private @NotNull Outcome land(@NotNull Player officer, @NotNull CriminalRecord record, @NotNull StatusLine line) {
        NavigableMenu landing = PlayerFileMenu.fileOrRecord(officer, plugin, record, targetName);
        return Outcome.onto(line, _ -> true,
                () -> Pending.now(landing.permitted(officer)
                        ? landing
                        : new WantedCreateMenu(plugin, targetUniqueIdentifier, targetName, placeholders, null)));
    }

    /**
     * The note stored on the ledger entry, shown by the wanted screens through {@code %metadata%}.
     * It carries its own label, because an entry's note is not always a victim. The account name is
     * stored, not the identifier: this is text somebody reads.
     */
    static @NotNull String victimNote(@NotNull String victimName) {
        return "Victim: " + victimName;
    }
}
