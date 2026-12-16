package com.minecraftcitiesnetwork.homelandsecurity.record.file;

import com.minecraftcitiesnetwork.homelandsecurity.api.jail.JailingManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.CriminalRecord;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.PlayerTrackingManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.PlayerTrackingManager.StartResult;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.WantedLevelHistoryEntryDto;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.DialogStyle;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenSettings;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenText;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.ButtonRole;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.ConfirmScreen;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.MenuDialogs;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.MenuNavigator;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.NavigableMenu;
import com.minecraftcitiesnetwork.homelandsecurity.fine.Cents;
import com.minecraftcitiesnetwork.homelandsecurity.fine.FineDebts;
import com.minecraftcitiesnetwork.homelandsecurity.jail.WantedChargeLedger;
import com.minecraftcitiesnetwork.homelandsecurity.record.CriminalRecordPlaceholders;
import com.minecraftcitiesnetwork.homelandsecurity.record.RecordHost;
import com.minecraftcitiesnetwork.homelandsecurity.record.StaffReasons;
import com.minecraftcitiesnetwork.homelandsecurity.record.file.PlayerActionConfirmMenuSettings.ActionTextSettings;
import com.minecraftcitiesnetwork.homelandsecurity.record.file.PlayerFileActions.Action;
import com.minecraftcitiesnetwork.homelandsecurity.util.Actors;
import com.minecraftcitiesnetwork.homelandsecurity.util.DurationUtil;
import com.minecraftcitiesnetwork.homelandsecurity.util.Failures;
import io.papermc.paper.dialog.DialogResponseView;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * The confirmation of one of the player file's staff actions: what will happen, one button, and
 * Cancel. The button calls what the action's command calls, and the result lands on the file.
 */
public class PlayerActionConfirmMenu extends ConfirmScreen {

    /** This feature's view of the plugin, beside the base class's, which keeps only what every confirmation needs. */
    private final @NotNull RecordHost recordHost;

    /** Which action is being confirmed. */
    public enum Kind {
        /** Starts a track, as the wanted history screen's Track does. */
        TRACK(Action.TRACK),
        /** Stops the track the viewer has on this player. */
        STOP_TRACK(Action.TRACK),
        /** What {@code /hs admin wanted clear} does. */
        CLEAR_WANTED_POINTS(Action.CLEAR_WANTED_POINTS),
        /** What {@code /hs admin debt forgive} does. */
        FORGIVE_ALL(Action.FORGIVE_ALL),
        /** What {@code /hs admin release} does. */
        RELEASE(Action.RELEASE);

        private final @NotNull Action action;

        Kind(@NotNull Action action) {
            this.action = action;
        }
    }

    /** The title of one action's confirmation: the shared area and that action's subject. */
    private record Titles(@NotNull String titleArea, @NotNull String titleSubject) implements ScreenSettings {
    }

    private final @NotNull Player viewer;
    private final @NotNull CriminalRecord criminalRecord;
    private final @NotNull String playerName;
    private final @NotNull Kind kind;

    /** Built the first time it is needed, on the main thread: it formats money and reads the debts. */
    private @Nullable ScreenText<Titles> text;

    private PlayerActionConfirmMenu(
            @NotNull RecordHost plugin,
            @NotNull Player viewer,
            @NotNull CriminalRecord criminalRecord,
            @NotNull String playerName,
            @NotNull Kind kind) {
        super(plugin);
        this.recordHost = plugin;
        this.viewer = viewer;
        this.criminalRecord = criminalRecord;
        this.playerName = playerName;
        this.kind = kind;
    }

    /** Opens the confirmation on top of the player file. */
    public static void open(@NotNull Player viewer, @NotNull RecordHost plugin,
                            @NotNull CriminalRecord criminalRecord, @NotNull String playerName, @NotNull Kind kind) {
        MenuNavigator.open(viewer, new PlayerActionConfirmMenu(plugin, viewer, criminalRecord, playerName, kind));
    }

    private @NotNull PlayerActionConfirmMenuSettings settings() {
        return recordHost.playerActionConfirmMenuConfig();
    }

    /**
     * Whether a Track button has anything to do for this officer: a track of theirs to stop, or one
     * that could start now (they are online, tracking is on and the officer is not the target). The
     * player file and the wanted history ask it, so neither offers a track that could only be refused.
     * The confirmation asks the same {@code canStart}, through {@link #trackRefusal(RecordHost, Player, UUID)}.
     */
    public static boolean offersTrack(@NotNull RecordHost plugin, @NotNull Player officer, @NotNull UUID playerId) {
        return trackKind(plugin, officer, playerId) == Kind.STOP_TRACK
                || plugin.playerTrackingManager().canStart(officer, playerId) == StartResult.STARTED;
    }

    /** Stop when {@code officer} is already tracking {@code playerId}, Track otherwise. */
    public static @NotNull Kind trackKind(@NotNull RecordHost plugin, @NotNull Player officer, @NotNull UUID playerId) {
        return plugin.playerTrackingManager().getTrackedTarget(officer.getUniqueId()).filter(playerId::equals).isPresent()
                ? Kind.STOP_TRACK : Kind.TRACK;
    }

    private @NotNull ActionTextSettings action() {
        PlayerActionConfirmMenuSettings settings = settings();
        return switch (kind) {
            case TRACK -> settings.track();
            case STOP_TRACK -> settings.stopTrack();
            case CLEAR_WANTED_POINTS -> settings.clearWanted();
            case FORGIVE_ALL -> settings.forgive();
            case RELEASE -> settings.release();
        };
    }

    @Override
    protected @NotNull ScreenText<Titles> text() {
        if (text == null) {
            text = new ScreenText<>(new Titles(settings().titleArea(), action().titleSubject()), placeholders());
        }
        return text;
    }

    private @NotNull Map<String, String> placeholders() {
        UUID playerId = criminalRecord.ownerUniqueIdentifier();
        int outstandingPoints = 0;
        for (WantedLevelHistoryEntryDto entry : WantedChargeLedger.outstandingEntries(criminalRecord)) {
            outstandingPoints += entry.newWantedLevel() - entry.previousWantedLevel();
        }
        Map<String, String> placeholders = new HashMap<>();
        placeholders.put("%player_name%", playerName);
        placeholders.put("%wanted_level%", String.valueOf(criminalRecord.wantedLevel()));
        placeholders.put("%outstanding_points%", String.valueOf(outstandingPoints));
        placeholders.put("%owed%", Cents.format(recordHost.payoutService(), CriminalRecordPlaceholders.owedBy(recordHost, playerId)));
        placeholders.put("%count%", String.valueOf(recordHost.findFineDebts()
                .map(debts -> debts.outstandingDebts(playerId).size()).orElse(0)));
        placeholders.put("%remaining%", DurationUtil.format(PlayerFileMenu.remainingMs(recordHost, playerId)));
        return placeholders;
    }

    @Override
    public @NotNull NavigableMenu reopen() {
        return new PlayerActionConfirmMenu(recordHost, viewer, criminalRecord, playerName, kind);
    }

    @Override
    protected @NotNull List<? extends DialogBody> details(@NotNull DialogStyle style) {
        return List.of(MenuDialogs.text(style, text().text(action().bodyLine())));
    }

    @Override
    protected @NotNull ButtonRole role() {
        return kind == Kind.TRACK || kind == Kind.STOP_TRACK ? ButtonRole.ACTION : ButtonRole.IRREVERSIBLE;
    }

    @Override
    protected @NotNull Component confirmLabel() {
        return text().text(action().confirmLabel());
    }

    /** The viewer holds what the action needs, and is not tracking themselves. */
    @Override
    public boolean permitted(@NotNull Player player) {
        return PlayerFileActions.permitted(kind.action, player::hasPermission)
                && !(kind == Kind.TRACK && player.getUniqueId().equals(criminalRecord.ownerUniqueIdentifier()));
    }

    /** A track that cannot start, because tracking is off or the player is offline, is not offered: the screen says why in its place. */
    @Override
    protected boolean canAct(@NotNull Player actor) {
        return kind != Kind.TRACK || trackRefusal(actor).isEmpty();
    }

    /** Why a Track cannot start; nothing for the other kinds, whose buttons are always offered. */
    @Override
    protected @NotNull Optional<Component> whyNot(@NotNull Player actor) {
        return kind == Kind.TRACK ? trackRefusal(actor).map(line -> text().text(line)) : Optional.empty();
    }

    /** The line for a track that cannot start, tracking switched off or the player gone; empty when one can. */
    private @NotNull Optional<String> trackRefusal(@NotNull Player officer) {
        return trackRefusal(recordHost, officer, criminalRecord.ownerUniqueIdentifier());
    }

    /**
     * The line, still to be rendered with {@code %player_name%}, for a track {@code officer} cannot
     * start on {@code playerId} now; empty when one can. The wanted history's Track says the same
     * thing when its click finds the track gone.
     */
    public static @NotNull Optional<String> trackRefusal(@NotNull RecordHost plugin, @NotNull Player officer, @NotNull UUID playerId) {
        return refusalLine(plugin.playerActionConfirmMenuConfig(), plugin.playerTrackingManager().canStart(officer, playerId));
    }

    private static @NotNull Optional<String> refusalLine(@NotNull PlayerActionConfirmMenuSettings settings, @NotNull StartResult result) {
        return switch (result) {
            case STARTED -> Optional.empty();
            case SELF -> Optional.of(settings.trackSelfResult());
            case SWITCHED_OFF -> Optional.of(settings.trackOffResult());
            case OFFLINE -> Optional.of(settings.trackOfflineStatus());
        };
    }

    /** Every refusal and result lands on the player file with a line at the top. */
    @Override
    protected @NotNull CompletableFuture<Outcome> act(
            @NotNull Player staff, @NotNull DialogResponseView response) {
        text(); // built here, on the main thread, before a result is worded off it
        return switch (kind) {
            case TRACK -> track(staff).now();
            case STOP_TRACK -> stopTrack(staff).now();
            case CLEAR_WANTED_POINTS -> clearWantedPoints(staff);
            case FORGIVE_ALL -> forgiveAll(staff).now();
            case RELEASE -> release(staff);
        };
    }

    /** What the wanted history screen's Track does when it starts one. */
    private @NotNull Outcome track(@NotNull Player officer) {
        StartResult result = recordHost.playerTrackingManager().startTracking(officer, criminalRecord.ownerUniqueIdentifier(), playerName);
        return refusalLine(settings(), result).map(this::error)
                .orElseGet(() -> done(settings().track().doneStatus(), Map.of()));
    }

    /**
     * What the wanted history screen's Track does when the officer is already tracking this player.
     * A track that has ended since, or moved to somebody else, is left alone and said so: the
     * officer's compass is not on this player.
     */
    private @NotNull Outcome stopTrack(@NotNull Player officer) {
        PlayerTrackingManager tracking = recordHost.playerTrackingManager();
        if (tracking.getTrackedTarget(officer.getUniqueId()).filter(criminalRecord.ownerUniqueIdentifier()::equals).isEmpty()) {
            return error(settings().stopTrackNoneResult());
        }
        tracking.stopTracking(officer.getUniqueId());
        return done(settings().stopTrack().doneStatus(), Map.of());
    }

    /** What {@code /hs admin wanted clear} does: release the record, then save it. */
    private @NotNull CompletableFuture<Outcome> clearWantedPoints(@NotNull Player staff) {
        int oldLevel = criminalRecord.wantedLevel();
        criminalRecord.release(Actors.identifier(staff), StaffReasons.WANTED_CLEARED);
        int newLevel = criminalRecord.wantedLevel();
        return recordHost.playerRecordManager().saveCriminalRecord(criminalRecord).handle((saved, failure) ->
                failure == null
                        ? done(settings().clearWanted().doneStatus(),
                                Map.of("%from%", String.valueOf(oldLevel), "%to%", String.valueOf(newLevel)))
                        : failed(failure));
    }

    /** What {@code /hs admin debt forgive} does. */
    private @NotNull Outcome forgiveAll(@NotNull Player staff) {
        Optional<FineDebts> debtsFound = recordHost.findFineDebts();
        if (debtsFound.isEmpty()) {
            return notReady();
        }
        FineDebts debts = debtsFound.orElseThrow();
        long forgiven = debts.forgive(criminalRecord.ownerUniqueIdentifier(), Actors.identifier(staff));
        if (forgiven <= 0L) {
            return error(settings().forgiveNoneStatus());
        }
        return done(settings().forgive().doneStatus(),
                Map.of("%amount%", Cents.format(recordHost.payoutService(), forgiven)));
    }

    /** What {@code /hs admin release} does. */
    private @NotNull CompletableFuture<Outcome> release(@NotNull Player staff) {
        Optional<JailingManager> jailingFound = recordHost.findJailingManager();
        if (jailingFound.isEmpty()) {
            return notReady().now();
        }
        JailingManager jailing = jailingFound.orElseThrow();
        UUID targetId = criminalRecord.ownerUniqueIdentifier();
        long remainingMs = jailing.getRemainingSentenceMs(targetId).orElse(0L);
        if (remainingMs <= 0L) {
            return error(settings().releaseNotServingStatus()).now();
        }
        return jailing.releaseSentence(targetId, Actors.identifier(staff), StaffReasons.RELEASED)
                .handle((released, failure) -> failure == null
                        ? done(settings().release().doneStatus(), Map.of("%remaining%", DurationUtil.format(remainingMs)))
                        : failed(failure));
    }

    private @NotNull Outcome notReady() {
        return PlayerFileMenu.notReady(recordHost);
    }

    private @NotNull Outcome done(@NotNull String template, @NotNull Map<String, String> values) {
        return Outcome.ok(text().text(template, values), PlayerFileMenu.class);
    }

    private @NotNull Outcome error(@NotNull String template) {
        return Outcome.error(text().text(template), PlayerFileMenu.class);
    }

    private @NotNull Outcome failed(@NotNull Throwable failure) {
        return Outcome.error(text().text(settings().failedStatus(),
                Map.of("%error%", Failures.messageOf(failure))), PlayerFileMenu.class);
    }
}
