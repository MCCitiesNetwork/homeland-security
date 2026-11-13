package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record;

import io.papermc.paper.dialog.DialogResponseView;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.data.record.WantedLevelHistoryEntryDto;
import net.democracycraft.homelandSecurity.api.gameplay.jail.JailingManager;
import net.democracycraft.homelandSecurity.api.gameplay.record.CriminalRecord;
import net.democracycraft.homelandSecurity.api.service.PlayerTrackingManager;
import net.democracycraft.homelandSecurity.internal.gameplay.debt.FineDebts;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.DialogStyle;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenSettings;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenText;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record.PlayerActionConfirmMenuSettings;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record.PlayerActionConfirmMenuSettings.ActionText;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record.PlayerFileActions.Action;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.ButtonRole;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.ConfirmScreen;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.MenuDialogs;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.MenuNavigator;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.NavigableMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.jail.WantedChargeLedger;
import net.democracycraft.homelandSecurity.internal.gameplay.record.StaffReasons;
import net.democracycraft.homelandSecurity.internal.service.Cents;
import net.democracycraft.homelandSecurity.internal.util.Actors;
import net.democracycraft.homelandSecurity.internal.util.DurationUtil;
import net.democracycraft.homelandSecurity.internal.util.Failures;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * The confirmation of one of the player file's staff actions: what will happen, one button, and
 * Cancel. The button calls what the action's command calls, and the result lands on the file.
 */
public class PlayerActionConfirmMenu extends ConfirmScreen {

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
            @NotNull HomelandSecurity plugin,
            @NotNull Player viewer,
            @NotNull CriminalRecord criminalRecord,
            @NotNull String playerName,
            @NotNull Kind kind) {
        super(plugin);
        this.viewer = viewer;
        this.criminalRecord = criminalRecord;
        this.playerName = playerName;
        this.kind = kind;
    }

    /** Opens the confirmation on top of the player file. */
    public static void open(@NotNull Player viewer, @NotNull HomelandSecurity plugin,
                            @NotNull CriminalRecord criminalRecord, @NotNull String playerName, @NotNull Kind kind) {
        MenuNavigator.open(viewer, new PlayerActionConfirmMenu(plugin, viewer, criminalRecord, playerName, kind));
    }

    private @NotNull PlayerActionConfirmMenuSettings settings() {
        return plugin.getPlayerActionConfirmMenuConfig();
    }

    /** Stop when {@code officer} is already tracking {@code playerId}, Track otherwise. */
    static @NotNull Kind trackKind(@NotNull HomelandSecurity plugin, @NotNull Player officer, @NotNull UUID playerId) {
        return playerId.equals(plugin.getPlayerTrackingManager().getTrackedTarget(officer.getUniqueId()))
                ? Kind.STOP_TRACK : Kind.TRACK;
    }

    private @NotNull ActionText action() {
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
        UUID playerId = criminalRecord.getOwnerUniqueIdentifier();
        int outstandingPoints = 0;
        for (WantedLevelHistoryEntryDto entry : WantedChargeLedger.outstandingEntries(criminalRecord)) {
            outstandingPoints += entry.newWantedLevel() - entry.previousWantedLevel();
        }
        Map<String, String> placeholders = new HashMap<>();
        placeholders.put("%player_name%", playerName);
        placeholders.put("%wanted_level%", String.valueOf(criminalRecord.getWantedLevel()));
        placeholders.put("%outstanding_points%", String.valueOf(outstandingPoints));
        placeholders.put("%owed%", Cents.format(plugin.getPayoutService(), DebtPlaceholders.owedBy(plugin, playerId)));
        placeholders.put("%count%", String.valueOf(plugin.findFineDebts()
                .map(debts -> debts.outstandingDebts(playerId).size()).orElse(0)));
        placeholders.put("%remaining%", DurationUtil.format(PlayerFileMenu.remainingMs(plugin, playerId)));
        return placeholders;
    }

    @Override
    public @NotNull NavigableMenu reopen() {
        return new PlayerActionConfirmMenu(plugin, viewer, criminalRecord, playerName, kind);
    }

    @Override
    protected @NotNull List<? extends @Nullable DialogBody> details(@NotNull DialogStyle style) {
        return List.of(MenuDialogs.text(style, text().text(action().body())));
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
                && !(kind == Kind.TRACK && player.getUniqueId().equals(criminalRecord.getOwnerUniqueIdentifier()));
    }

    /** Every refusal and result lands on the player file with a line at the top. */
    @Override
    protected @NotNull CompletableFuture<@Nullable Outcome> act(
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
        UUID targetId = criminalRecord.getOwnerUniqueIdentifier();
        Player target = plugin.getServer().getPlayer(targetId);
        if (target == null || !target.isOnline()) {
            return error(settings().trackOfflineStatus());
        }
        plugin.getPlayerTrackingManager().startTracking(officer, targetId, playerName);
        return done(settings().track().doneStatus(), Map.of());
    }

    /** What the wanted history screen's Track does when the officer is already tracking this player. */
    private @NotNull Outcome stopTrack(@NotNull Player officer) {
        PlayerTrackingManager tracking = plugin.getPlayerTrackingManager();
        if (criminalRecord.getOwnerUniqueIdentifier().equals(tracking.getTrackedTarget(officer.getUniqueId()))) {
            tracking.stopTracking(officer.getUniqueId());
        }
        return done(settings().stopTrack().doneStatus(), Map.of());
    }

    /** What {@code /hs admin wanted clear} does: release the record, then save it. */
    private @NotNull CompletableFuture<@Nullable Outcome> clearWantedPoints(@NotNull Player staff) {
        int oldLevel = criminalRecord.getWantedLevel();
        criminalRecord.release(Actors.identifier(staff), StaffReasons.WANTED_CLEARED);
        int newLevel = criminalRecord.getWantedLevel();
        return plugin.getPlayerRecordManager().saveCriminalRecord(criminalRecord).handle((saved, failure) ->
                failure == null
                        ? done(settings().clearWanted().doneStatus(),
                                Map.of("%from%", String.valueOf(oldLevel), "%to%", String.valueOf(newLevel)))
                        : failed(failure));
    }

    /** What {@code /hs admin debt forgive} does. */
    private @NotNull Outcome forgiveAll(@NotNull Player staff) {
        FineDebts debts = plugin.findFineDebts().orElse(null);
        if (debts == null) {
            return notReady();
        }
        long forgiven = debts.forgive(criminalRecord.getOwnerUniqueIdentifier(), Actors.identifier(staff));
        if (forgiven <= 0L) {
            return error(settings().forgiveNoneStatus());
        }
        return done(settings().forgive().doneStatus(),
                Map.of("%amount%", Cents.format(plugin.getPayoutService(), forgiven)));
    }

    /** What {@code /hs admin release} does. */
    private @NotNull CompletableFuture<@Nullable Outcome> release(@NotNull Player staff) {
        JailingManager jailing = plugin.findJailingManager().orElse(null);
        if (jailing == null) {
            return notReady().now();
        }
        UUID targetId = criminalRecord.getOwnerUniqueIdentifier();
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
        return PlayerFileMenu.notReady(plugin);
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
