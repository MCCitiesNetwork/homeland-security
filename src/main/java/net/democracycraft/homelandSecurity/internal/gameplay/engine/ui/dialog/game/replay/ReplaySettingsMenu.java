package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.replay;

import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.dialog.DialogResponseView;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.replay.Replay;
import net.democracycraft.homelandSecurity.api.gameplay.replay.ReplayState;
import net.democracycraft.homelandSecurity.api.gameplay.replay.camera.CameraController;
import net.democracycraft.homelandSecurity.api.util.CaseReference;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.democracycraft.homelandSecurity.internal.data.config.game.ReplayConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.DialogStyle;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.replay.ReplaySettingsMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.Breadcrumb;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.ButtonRole;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.MenuButton;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.MenuDialogs;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.StatusLine;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.MenuNavigator;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.NavigableMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.replay.InvestigationReplayImp;
import net.democracycraft.homelandSecurity.internal.gameplay.replay.camera.ReplayCameraPermissions;
import net.democracycraft.homelandSecurity.internal.util.message.MessageKeys;
import net.democracycraft.homelandSecurity.internal.util.message.Messages;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * The replay settings screen a bare {@code /hs replay} opens for somebody already watching one.
 * <p>
 * Every control goes through exactly the call its chat form makes - {@code pause()},
 * {@code play()}, {@code reverse()}, {@code setSpeedMultiplier(...)}, the camera controller's
 * {@code freecam}/{@code lockToPath}/{@code spectate}, and the manager's {@code leave} - so the menu
 * can never do something the commands cannot. Pausing the replay and telling the other viewers
 * happens in {@code ReplayCommand}, before this menu is built; the {@link #open} here only builds
 * and shows, so reopening the screen to show a result does not pause the replay again or spam the
 * room.
 * <p>
 * Resume, the camera button, a participant chosen to watch through and Stop put the viewer back in
 * the world, so they close the screen and answer in chat. Pause, the direction button and Apply
 * Speed reopen the screen with the result at the top. A click after the replay has ended closes the
 * screen and says so in chat, since there is nothing left on it to control.
 * <p>
 * Buttons that do not apply are not rendered at all (the provider returns null). Pause/Resume shows
 * whichever one the state allows, and neither at the frozen end, where only the direction button
 * moves the replay again. The camera button needs the free-camera permission and Watch From a
 * Player the spectate one, and both a seat behind the camera. Every handler re-resolves the replay
 * and re-checks its gate before acting, because the dialog sits on screen while the world changes
 * and a click is client input.
 * <p>
 * The speed slider's bounds are read from the live {@link ReplayConfig} when the dialog is built,
 * never captured: {@code /hs reload} swaps that instance, and the slider must always offer the
 * same range {@code /hs replay speed} accepts.
 */
public class ReplaySettingsMenu implements NavigableMenu {

    /** The node {@code /hs replay} asks for, which the screens under this one share. */
    public static final HomelandSecurityPermission PERMISSION = HomelandSecurityPermission.REPLAY;

    private static final String SPEED_INPUT = "replay_speed";

    private final @NotNull HomelandSecurity plugin;
    private final @NotNull Player viewer;

    private ReplaySettingsMenu(@NotNull HomelandSecurity plugin, @NotNull Player viewer) {
        this.plugin = plugin;
        this.viewer = viewer;
    }

    /**
     * Builds the menu against the viewer's replay as it stands right now and shows it. It pauses
     * nothing and notifies nobody - that belongs to the command that opened the menu. A viewer who
     * is not in a replay gets the same refusal the commands give instead of a screen full of
     * controls wired to nothing.
     */
    public static void open(@NotNull HomelandSecurity plugin, @NotNull Player viewer) {
        if (viewedReplay(plugin, viewer) == null) {
            Messages.send(viewer, MessageKeys.REPLAY_NOT_VIEWING);
            return;
        }
        MenuNavigator.openRoot(viewer, new ReplaySettingsMenu(plugin, viewer));
    }

    @Override
    public @NotNull Dialog render(@Nullable StatusLine status) {
        DialogStyle style = plugin.getDialogStyle();
        ReplaySettingsMenuConfig text = text(plugin, currentReplay());
        return MenuDialogs.screen(
                this,
                style,
                Breadcrumb.title(style, text.area(), text.title()),
                status,
                Arrays.asList(statusBody(style, text)),
                List.of(speedInput(style, text)),
                Arrays.asList(
                        watchPlayerButton(style, text),
                        playbackButton(style, text),
                        directionButton(style, text),
                        cameraButton(style, text),
                        applySpeedButton(style, text),
                        stopButton(style, text)),
                // The replay stays as the buttons left it.
                MenuDialogs.backExit(style, viewer));
    }

    @Override
    public @NotNull NavigableMenu reopen() {
        return new ReplaySettingsMenu(plugin, viewer);
    }

    /** What {@code /hs replay} asks. */
    @Override
    public boolean permitted(@NotNull Player player) {
        return PERMISSION.has(player);
    }

    @Override
    public @NotNull Component subject() {
        return text(plugin, currentReplay()).title();
    }

    /** Read as it is now, since {@code /hs reload} swaps the settings. */
    static @NotNull ReplaySettingsMenuConfig text(@NotNull HomelandSecurity plugin, @Nullable Replay replay) {
        return new ReplaySettingsMenuConfig(plugin.getReplaySettingsMenuConfig(), caseReferenceOf(replay));
    }

    /** The case {@code replay} replays, or the replay's own reference for a replay of something else. */
    private static @NotNull String caseReferenceOf(@Nullable Replay replay) {
        if (replay instanceof InvestigationReplayImp<?> investigationReplay) {
            return CaseReference.of(investigationReplay.getInvestigation().getUniqueIdentifier());
        }
        return CaseReference.of(replay == null ? null : replay.getUniqueIdentifier());
    }

    /** State, direction and speed as they are at build time - a reopen is what refreshes them. */
    private @Nullable DialogBody statusBody(@NotNull DialogStyle style, @NotNull ReplaySettingsMenuConfig text) {
        Replay replay = currentReplay();
        Map<String, String> values = new HashMap<>();
        values.put("%state%", text.stateLabel(replay == null ? null : replay.getState()));
        values.put("%direction%", text.directionLabel(replay == null ? null : replay.getDirection()));
        values.put("%speed%", replay == null ? "" : formatMultiplier(replay.getSpeedMultiplier()));
        return MenuDialogs.text(style, text.text(text.settings().statusTextMiniMessage(), values));
    }

    /**
     * Playback speed, bounded by the live replay config - the same clamp {@code /hs replay speed}
     * applies - and starting from the speed the replay is actually at.
     */
    private @NotNull DialogInput speedInput(@NotNull DialogStyle style, @NotNull ReplaySettingsMenuConfig text) {
        ReplayConfig replayConfig = plugin.getReplayConfig();
        float minimum = (float) replayConfig.minSpeedMultiplier();
        float maximum = (float) replayConfig.getMaxSpeedMultiplier();

        Replay replay = currentReplay();
        // Clamped for the one case where a reload narrowed the bounds under a running replay; an
        // initial outside the range would keep the slider from rendering at all.
        float current = replay == null
                ? minimum
                : (float) replayConfig.clampSpeed(replay.getSpeedMultiplier());

        return DialogInput.numberRange(
                        SPEED_INPUT,
                        text.text(text.settings().speedInputLabelMiniMessage()),
                        minimum,
                        maximum
                ).width(style.bodyWidth())
                .labelFormat("%s: %s")
                .initial(current)
                .step((float) text.settings().speedInputStep())
                .build();
    }

    /** Opens the participants to watch through. Only for a seated viewer with the spectate permission. */
    private @Nullable MenuButton watchPlayerButton(@NotNull DialogStyle style, @NotNull ReplaySettingsMenuConfig text) {
        if (seatedReplay(plugin, viewer, ReplayCameraPermissions.SPECTATE) == null) {
            return null;
        }
        return MenuDialogs.button(style, ButtonRole.OPEN, text.text(text.settings().watchPlayerLabel()), null,
                (player, _) -> {
                    if (seatedReplay(plugin, player, ReplayCameraPermissions.SPECTATE) == null) {
                        MenuNavigator.complete(player, StatusLine.error(text.text(text.settings().notSeatedStatus())));
                        return;
                    }
                    MenuNavigator.open(player, new ReplayWatchMenu(plugin, player));
                });
    }

    /** Pause while playing, Resume while paused, and neither in any other state. */
    private @Nullable MenuButton playbackButton(@NotNull DialogStyle style, @NotNull ReplaySettingsMenuConfig text) {
        Replay replay = currentReplay();
        ReplayControls.Playback playback = ReplayControls.playback(replay == null ? null : replay.getState());
        if (playback == null) {
            return null;
        }
        return switch (playback) {
            case PAUSE -> MenuDialogs.button(style, ButtonRole.ACTION, text.text(text.settings().pauseLabel()), null,
                    (player, _) -> pause(player, text));
            case RESUME -> MenuDialogs.button(style, ButtonRole.ACTION, text.text(text.settings().resumeLabel()), null,
                    (player, _) -> resume(player, text));
        };
    }

    /** What {@code /hs replay pause} calls. The screen stays up with the new state. */
    private void pause(@NotNull Player player, @NotNull ReplaySettingsMenuConfig text) {
        Replay replay = viewedReplay(plugin, player);
        if (replay == null) {
            notViewing(player);
            return;
        }
        replay.pause();
        MenuNavigator.complete(player, StatusLine.ok(text.text(text.settings().pausedStatus())));
    }

    /** What {@code /hs replay resume} calls, with the same refusal at the frozen end. */
    private void resume(@NotNull Player player, @NotNull ReplaySettingsMenuConfig text) {
        Replay replay = viewedReplay(plugin, player);
        if (replay == null) {
            notViewing(player);
            return;
        }
        // The replay may have run out while the menu sat on screen.
        if (replay.getState() == ReplayState.FINISHED) {
            MenuNavigator.complete(player, StatusLine.error(text.text(text.settings().finishedStatus())));
            return;
        }
        replay.play();
        Messages.send(player, MessageKeys.REPLAY_RESUMED);
    }

    /** Labelled with the direction it switches to. */
    private @Nullable MenuButton directionButton(@NotNull DialogStyle style, @NotNull ReplaySettingsMenuConfig text) {
        Replay replay = currentReplay();
        if (replay == null) {
            return null;
        }
        Component label = text.text(text.settings().directionButtonLabel(),
                Map.of("%direction%", text.directionLabel(replay.getDirection().opposite())));
        return MenuDialogs.button(style, ButtonRole.SETTING, label, null, (player, _) -> reverse(player, text));
    }

    /** What {@code /hs replay reverse} calls. */
    private void reverse(@NotNull Player player, @NotNull ReplaySettingsMenuConfig text) {
        Replay replay = viewedReplay(plugin, player);
        if (replay == null) {
            notViewing(player);
            return;
        }
        replay.reverse();
        // Reverse also sets a paused replay playing, which the reopened screen's state line shows.
        MenuNavigator.complete(player, StatusLine.ok(text.text(text.settings().reversedStatus(),
                Map.of("%direction%", text.directionLabel(replay.getDirection())))));
    }

    /**
     * Freecam while riding the path, and Lock Camera while flying free or watching through a
     * participant. Only for a seated viewer with the free-camera permission.
     */
    private @Nullable MenuButton cameraButton(@NotNull DialogStyle style, @NotNull ReplaySettingsMenuConfig text) {
        InvestigationReplayImp<?> replay = seatedReplay(plugin, viewer, ReplayCameraPermissions.FREECAM);
        if (replay == null) {
            return null;
        }
        return switch (cameraAction(replay, viewer)) {
            case FREECAM -> MenuDialogs.button(style, ButtonRole.SETTING, text.text(text.settings().freecamLabel()),
                    null, (player, _) -> freecam(player, text));
            case LOCK -> MenuDialogs.button(style, ButtonRole.SETTING, text.text(text.settings().lockcamLabel()),
                    null, (player, _) -> lockcam(player, text));
        };
    }

    /** What {@code /hs replay freecam} calls. */
    private void freecam(@NotNull Player player, @NotNull ReplaySettingsMenuConfig text) {
        InvestigationReplayImp<?> replay = seatedReplay(plugin, player, ReplayCameraPermissions.FREECAM);
        if (replay == null) {
            MenuNavigator.complete(player, StatusLine.error(text.text(text.settings().notSeatedStatus())));
            return;
        }
        controllerOf(replay).freecam(player);
        Messages.send(player, MessageKeys.REPLAY_CAMERA_FREECAM);
    }

    /** What {@code /hs replay lockcam} calls. */
    private void lockcam(@NotNull Player player, @NotNull ReplaySettingsMenuConfig text) {
        InvestigationReplayImp<?> replay = seatedReplay(plugin, player, ReplayCameraPermissions.FREECAM);
        if (replay == null) {
            MenuNavigator.complete(player, StatusLine.error(text.text(text.settings().notSeatedStatus())));
            return;
        }
        controllerOf(replay).lockToPath(player);
        Messages.send(player, MessageKeys.REPLAY_CAMERA_LOCKED);
    }

    /**
     * Applies the slider through {@code setSpeedMultiplier}, which clamps to the configured
     * bounds exactly as {@code /hs replay speed} does, then reopens the screen with the speed that
     * was actually set at the top.
     */
    private @Nullable MenuButton applySpeedButton(@NotNull DialogStyle style, @NotNull ReplaySettingsMenuConfig text) {
        if (currentReplay() == null) {
            return null;
        }
        return MenuDialogs.button(style, ButtonRole.SETTING, text.text(text.settings().applySpeedLabel()), null,
                (player, response) -> applySpeed(player, response, text));
    }

    private void applySpeed(@NotNull Player player, @NotNull DialogResponseView response,
                            @NotNull ReplaySettingsMenuConfig text) {
        Replay replay = viewedReplay(plugin, player);
        if (replay == null) {
            notViewing(player);
            return;
        }
        Float requested = response.getFloat(SPEED_INPUT);
        if (requested == null) {
            MenuNavigator.refresh(player);
            return;
        }
        replay.setSpeedMultiplier(requested);
        MenuNavigator.complete(player, StatusLine.ok(text.text(text.settings().speedSetStatus(),
                Map.of("%speed%", formatMultiplier(replay.getSpeedMultiplier())))));
    }

    /** What {@code /hs replay stop} calls. {@code leave} sends its own message. */
    private @Nullable MenuButton stopButton(@NotNull DialogStyle style, @NotNull ReplaySettingsMenuConfig text) {
        if (currentReplay() == null) {
            return null;
        }
        return MenuDialogs.button(style, ButtonRole.IRREVERSIBLE, text.text(text.settings().stopLabel()), null,
                (player, _) -> plugin.findReplayManager()
                        .filter(manager -> manager.isViewing(player.getUniqueId()))
                        .ifPresentOrElse(manager -> manager.leave(player), () -> notViewing(player)));
    }

    /** The replay ended while the screen was open: nothing on it is left to control. */
    static void notViewing(@NotNull Player player) {
        player.closeDialog();
        Messages.send(player, MessageKeys.REPLAY_NOT_VIEWING);
    }

    private @Nullable Replay currentReplay() {
        return viewedReplay(plugin, viewer);
    }

    /** Null for a manager not built yet and for a player not inside a replay, alike. */
    static @Nullable Replay viewedReplay(@NotNull HomelandSecurity plugin, @NotNull Player player) {
        return plugin.findReplayManager()
                .map(manager -> manager.getReplayByViewer(player.getUniqueId()))
                .orElse(null);
    }

    /**
     * The replay this player is seated behind the camera of, or null: missing the base replay
     * permission or {@code cameraPermission}, no replay, no camera controller, or a camera that
     * never seated them. The same ladder {@code ReplayCommand.seatedViewer} climbs, minus the chat
     * refusals - here a null keeps the button off the screen.
     */
    static @Nullable InvestigationReplayImp<?> seatedReplay(
            @NotNull HomelandSecurity plugin,
            @NotNull Player player,
            @NotNull String cameraPermission
    ) {
        if (!PERMISSION.has(player) || !player.hasPermission(cameraPermission)) {
            return null;
        }
        if (!(viewedReplay(plugin, player) instanceof InvestigationReplayImp<?> replayImp)) {
            return null;
        }
        CameraController controller = replayImp.getCameraRig().getController();
        if (controller == null || controller.getCamera(player.getUniqueId()).isEmpty()) {
            return null;
        }
        return replayImp;
    }

    /** The controller of a replay {@link #seatedReplay} returned, which has one. */
    static @NotNull CameraController controllerOf(@NotNull InvestigationReplayImp<?> replay) {
        return Objects.requireNonNull(replay.getCameraRig().getController(), "controller");
    }

    private static @NotNull ReplayControls.Camera cameraAction(@NotNull InvestigationReplayImp<?> replay,
                                                               @NotNull Player player) {
        CameraController controller = controllerOf(replay);
        return ReplayControls.camera(controller.isFreecam(player.getUniqueId()),
                controller.getSpectatedActor(player.getUniqueId()).isPresent());
    }

    /**
     * {@code 2.0} reads as {@code 2} and {@code 1.50} as {@code 1.5}, never in scientific notation.
     * {@code /hs replay speed} echoes the speed this way too.
     */
    public static @NotNull String formatMultiplier(double multiplier) {
        return BigDecimal.valueOf(multiplier).stripTrailingZeros().toPlainString();
    }
}
