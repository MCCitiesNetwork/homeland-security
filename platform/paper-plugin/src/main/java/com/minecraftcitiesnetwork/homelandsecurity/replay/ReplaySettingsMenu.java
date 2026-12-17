package com.minecraftcitiesnetwork.homelandsecurity.replay;

import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.dialog.DialogResponseView;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.Replay;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.ReplayState;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.camera.CameraController;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.CaseReference;
import com.minecraftcitiesnetwork.homelandsecurity.api.permission.HomelandSecurityPermission;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.DialogStyle;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.Breadcrumb;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.ButtonRole;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.MenuButton;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.MenuDialogs;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.StatusLine;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.MenuNavigator;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.NavigableMenu;
import com.minecraftcitiesnetwork.homelandsecurity.replay.camera.ReplayCameraPermissions;
import com.minecraftcitiesnetwork.homelandsecurity.text.MessageKeys;
import com.minecraftcitiesnetwork.homelandsecurity.text.Messages;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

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
 * The speed slider's bounds are read from the live {@link ReplaySettings} when the dialog is built,
 * never captured: {@code /hs reload} swaps that instance, and the slider must always offer the
 * same range {@code /hs replay speed} accepts.
 */
public class ReplaySettingsMenu implements NavigableMenu {

    /** The node {@code /hs replay} asks for, which the screens under this one share. */
    public static final @NotNull HomelandSecurityPermission PERMISSION = HomelandSecurityPermission.REPLAY;

    private static final @NotNull String SPEED_INPUT = "replay_speed";

    private final @NotNull ReplayHost plugin;
    private final @NotNull Player viewer;

    private ReplaySettingsMenu(@NotNull ReplayHost plugin, @NotNull Player viewer) {
        this.plugin = plugin;
        this.viewer = viewer;
    }

    /**
     * Builds the menu against the viewer's replay as it stands right now and shows it. It pauses
     * nothing and notifies nobody - that belongs to the command that opened the menu. A viewer who
     * is not in a replay gets the same refusal the commands give instead of a screen full of
     * controls wired to nothing.
     */
    public static void open(@NotNull ReplayHost plugin, @NotNull Player viewer) {
        if (viewedReplay(plugin, viewer).isEmpty()) {
            Messages.send(viewer, MessageKeys.REPLAY_NOT_VIEWING);
            return;
        }
        MenuNavigator.openRoot(viewer, new ReplaySettingsMenu(plugin, viewer));
    }

    @Override
    public @NotNull Dialog render(@NotNull StatusLine status) {
        DialogStyle style = plugin.dialogStyle();
        ReplaySettingsMenuConfig text = currentText();
        return MenuDialogs.screen(
                this,
                style,
                Breadcrumb.title(style, text.area(), text.title()),
                status,
                List.of(statusBody(style, text)),
                List.of(speedInput(style, text)),
                List.of(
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
        return currentText().title();
    }

    /** The text for the viewer's replay as it is now. */
    private @NotNull ReplaySettingsMenuConfig currentText() {
        return currentReplay().map(replay -> text(plugin, replay)).orElseGet(() -> text(plugin));
    }

    /** Read as it is now, since {@code /hs reload} swaps the settings. */
    static @NotNull ReplaySettingsMenuConfig text(@NotNull ReplayHost plugin, @NotNull Replay replay) {
        return new ReplaySettingsMenuConfig(plugin.replaySettingsMenuConfig(), caseReferenceOf(replay));
    }

    /** {@link #text(ReplayHost, Replay)} for a viewer in no replay: the case reads as unknown. */
    static @NotNull ReplaySettingsMenuConfig text(@NotNull ReplayHost plugin) {
        return new ReplaySettingsMenuConfig(plugin.replaySettingsMenuConfig(), CaseReference.unknown());
    }

    /** The case {@code replay} replays, or the replay's own reference for a replay of something else. */
    private static @NotNull String caseReferenceOf(@NotNull Replay replay) {
        if (replay instanceof InvestigationReplayImp<?> investigationReplay) {
            return CaseReference.label(investigationReplay.investigation().uniqueIdentifier());
        }
        return CaseReference.of(replay.uniqueIdentifier());
    }

    /** State, direction and speed as they are at build time - a reopen is what refreshes them. */
    private @NotNull DialogBody statusBody(@NotNull DialogStyle style, @NotNull ReplaySettingsMenuConfig text) {
        Optional<Replay> replay = currentReplay();
        Map<String, String> values = new HashMap<>();
        values.put("%state%", replay.map(found -> text.stateLabel(found.state())).orElseGet(text::unknownLabel));
        values.put("%direction%", replay.map(found -> text.directionLabel(found.direction())).orElseGet(text::unknownLabel));
        values.put("%speed%", replay.map(found -> formatMultiplier(found.speedMultiplier())).orElse(""));
        return MenuDialogs.text(style, text.text(text.settings().statusTextMiniMessage(), values));
    }

    /**
     * Playback speed, bounded by the live replay config - the same clamp {@code /hs replay speed}
     * applies - and starting from the speed the replay is actually at.
     */
    private @NotNull DialogInput speedInput(@NotNull DialogStyle style, @NotNull ReplaySettingsMenuConfig text) {
        ReplaySettings replayConfig = plugin.replayConfig();
        float minimum = (float) replayConfig.minSpeedMultiplier();
        float maximum = (float) replayConfig.maxSpeedMultiplier();

        // Clamped for the one case where a reload narrowed the bounds under a running replay; an
        // initial outside the range would keep the slider from rendering at all.
        float current = currentReplay()
                .map(replay -> (float) replayConfig.clampSpeed(replay.speedMultiplier()))
                .orElse(minimum);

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
    private @NotNull MenuButton watchPlayerButton(@NotNull DialogStyle style, @NotNull ReplaySettingsMenuConfig text) {
        if (seatedReplay(plugin, viewer, ReplayCameraPermissions.SPECTATE).isEmpty()) {
            return MenuButton.none();
        }
        return MenuDialogs.button(style, ButtonRole.OPEN, text.text(text.settings().watchPlayerLabel()),
                (player, _) -> {
                    if (seatedReplay(plugin, player, ReplayCameraPermissions.SPECTATE).isEmpty()) {
                        MenuNavigator.complete(player, StatusLine.error(text.text(text.settings().notSeatedStatus())));
                        return;
                    }
                    MenuNavigator.open(player, new ReplayWatchMenu(plugin, player));
                });
    }

    /** Pause while playing, Resume while paused, and neither in any other state. */
    private @NotNull MenuButton playbackButton(@NotNull DialogStyle style, @NotNull ReplaySettingsMenuConfig text) {
        return currentReplay().flatMap(replay -> ReplayControls.playback(replay.state())).map(playback -> switch (playback) {
            case PAUSE -> MenuDialogs.button(style, ButtonRole.ACTION, text.text(text.settings().pauseLabel()),
                    (player, _) -> pause(player, text));
            case RESUME -> MenuDialogs.button(style, ButtonRole.ACTION, text.text(text.settings().resumeLabel()),
                    (player, _) -> resume(player, text));
        }).orElseGet(MenuButton::none);
    }

    /** What {@code /hs replay pause} calls. The screen stays up with the new state. */
    private void pause(@NotNull Player player, @NotNull ReplaySettingsMenuConfig text) {
        viewedReplay(plugin, player).ifPresentOrElse(replay -> {
            replay.pause();
            MenuNavigator.complete(player, StatusLine.ok(text.text(text.settings().pausedStatus())));
        }, () -> notViewing(player));
    }

    /** What {@code /hs replay resume} calls, with the same refusal at the frozen end. */
    private void resume(@NotNull Player player, @NotNull ReplaySettingsMenuConfig text) {
        viewedReplay(plugin, player).ifPresentOrElse(replay -> {
            // The replay may have run out while the menu sat on screen.
            if (replay.state() == ReplayState.FINISHED) {
                MenuNavigator.complete(player, StatusLine.error(text.text(text.settings().finishedStatus())));
                return;
            }
            replay.play();
            Messages.send(player, MessageKeys.REPLAY_RESUMED);
        }, () -> notViewing(player));
    }

    /** Labelled with the direction it switches to. */
    private @NotNull MenuButton directionButton(@NotNull DialogStyle style, @NotNull ReplaySettingsMenuConfig text) {
        return currentReplay().map(replay -> MenuDialogs.button(style, ButtonRole.SETTING,
                text.text(text.settings().directionButtonLabel(),
                        Map.of("%direction%", text.directionLabel(replay.direction().opposite()))),
                (player, _) -> reverse(player, text))).orElseGet(MenuButton::none);
    }

    /** What {@code /hs replay reverse} calls. */
    private void reverse(@NotNull Player player, @NotNull ReplaySettingsMenuConfig text) {
        viewedReplay(plugin, player).ifPresentOrElse(replay -> {
            replay.reverse();
            // Reverse also sets a paused replay playing, which the reopened screen's state line shows.
            MenuNavigator.complete(player, StatusLine.ok(text.text(text.settings().reversedStatus(),
                    Map.of("%direction%", text.directionLabel(replay.direction())))));
        }, () -> notViewing(player));
    }

    /**
     * Freecam while riding the path, and Lock Camera while flying free or watching through a
     * participant. Only for a seated viewer with the free-camera permission.
     */
    private @NotNull MenuButton cameraButton(@NotNull DialogStyle style, @NotNull ReplaySettingsMenuConfig text) {
        return seatedReplay(plugin, viewer, ReplayCameraPermissions.FREECAM).map(replay -> switch (cameraAction(replay, viewer)) {
            case FREECAM -> MenuDialogs.button(style, ButtonRole.SETTING, text.text(text.settings().freecamLabel()),
                    (player, _) -> freecam(player, text));
            case LOCK -> MenuDialogs.button(style, ButtonRole.SETTING, text.text(text.settings().lockcamLabel()),
                    (player, _) -> lockcam(player, text));
        }).orElseGet(MenuButton::none);
    }

    /** What {@code /hs replay freecam} calls. */
    private void freecam(@NotNull Player player, @NotNull ReplaySettingsMenuConfig text) {
        seatedReplay(plugin, player, ReplayCameraPermissions.FREECAM).ifPresentOrElse(replay -> {
            controllerOf(replay).freecam(player);
            Messages.send(player, MessageKeys.REPLAY_CAMERA_FREECAM);
        }, () -> MenuNavigator.complete(player, StatusLine.error(text.text(text.settings().notSeatedStatus()))));
    }

    /** What {@code /hs replay lockcam} calls. */
    private void lockcam(@NotNull Player player, @NotNull ReplaySettingsMenuConfig text) {
        seatedReplay(plugin, player, ReplayCameraPermissions.FREECAM).ifPresentOrElse(replay -> {
            controllerOf(replay).lockToPath(player);
            Messages.send(player, MessageKeys.REPLAY_CAMERA_LOCKED);
        }, () -> MenuNavigator.complete(player, StatusLine.error(text.text(text.settings().notSeatedStatus()))));
    }

    /**
     * Applies the slider through {@code setSpeedMultiplier}, which clamps to the configured
     * bounds exactly as {@code /hs replay speed} does, then reopens the screen with the speed that
     * was actually set at the top.
     */
    private @NotNull MenuButton applySpeedButton(@NotNull DialogStyle style, @NotNull ReplaySettingsMenuConfig text) {
        if (currentReplay().isEmpty()) {
            return MenuButton.none();
        }
        return MenuDialogs.button(style, ButtonRole.SETTING, text.text(text.settings().applySpeedLabel()),
                (player, response) -> applySpeed(player, response, text));
    }

    private void applySpeed(@NotNull Player player, @NotNull DialogResponseView response,
                            @NotNull ReplaySettingsMenuConfig text) {
        viewedReplay(plugin, player).ifPresentOrElse(replay -> {
            Float requested = response.getFloat(SPEED_INPUT);
            if (requested == null) {
                MenuNavigator.refresh(player);
                return;
            }
            replay.setSpeedMultiplier(requested);
            MenuNavigator.complete(player, StatusLine.ok(text.text(text.settings().speedSetStatus(),
                    Map.of("%speed%", formatMultiplier(replay.speedMultiplier())))));
        }, () -> notViewing(player));
    }

    /** What {@code /hs replay stop} calls. {@code leave} sends its own message. */
    private @NotNull MenuButton stopButton(@NotNull DialogStyle style, @NotNull ReplaySettingsMenuConfig text) {
        if (currentReplay().isEmpty()) {
            return MenuButton.none();
        }
        return MenuDialogs.button(style, ButtonRole.IRREVERSIBLE, text.text(text.settings().stopLabel()),
                (player, _) -> plugin.findReplayManager()
                        .filter(manager -> manager.isViewing(player.getUniqueId()))
                        .ifPresentOrElse(manager -> manager.leave(player), () -> notViewing(player)));
    }

    /** The replay ended while the screen was open: nothing on it is left to control. */
    static void notViewing(@NotNull Player player) {
        player.closeDialog();
        Messages.send(player, MessageKeys.REPLAY_NOT_VIEWING);
    }

    private @NotNull Optional<Replay> currentReplay() {
        return viewedReplay(plugin, viewer);
    }

    /** Empty for a manager not built yet and for a player not inside a replay, alike. */
    static @NotNull Optional<Replay> viewedReplay(@NotNull ReplayHost plugin, @NotNull Player player) {
        return plugin.findReplayManager().flatMap(manager -> manager.getReplayByViewer(player.getUniqueId()));
    }

    /**
     * The replay this player is seated behind the camera of, or empty: missing the base replay
     * permission or {@code cameraPermission}, no replay, no camera controller, or a camera that
     * never seated them. The same ladder {@code ReplayCommand.seatedViewer} climbs, minus the chat
     * refusals - here empty keeps the button off the screen.
     */
    static @NotNull Optional<InvestigationReplayImp<?>> seatedReplay(
            @NotNull ReplayHost plugin,
            @NotNull Player player,
            @NotNull String cameraPermission
    ) {
        if (!PERMISSION.has(player) || !player.hasPermission(cameraPermission)) {
            return Optional.empty();
        }
        Optional<InvestigationReplayImp<?>> viewed = viewedReplay(plugin, player).flatMap(replay ->
                replay instanceof InvestigationReplayImp<?> imp ? Optional.<InvestigationReplayImp<?>>of(imp) : Optional.empty());
        if (viewed.isEmpty()) {
            return Optional.empty();
        }
        InvestigationReplayImp<?> replayImp = viewed.orElseThrow();
        Optional<CameraController> controller = replayImp.cameraRig().controller();
        if (controller.isEmpty() || controller.orElseThrow().getCamera(player.getUniqueId()).isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(replayImp);
    }

    /** The controller of a replay {@link #seatedReplay} returned, which has one. */
    static @NotNull CameraController controllerOf(@NotNull InvestigationReplayImp<?> replay) {
        return replay.cameraRig().controller().orElseThrow(() -> new NullPointerException("controller"));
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
