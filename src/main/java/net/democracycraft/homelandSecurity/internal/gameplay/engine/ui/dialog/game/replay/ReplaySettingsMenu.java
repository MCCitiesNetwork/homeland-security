package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.replay;

import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.PlainMessageDialogBody;
import net.democracycraft.democracyLib.api.dialog.Dialog;
import net.democracycraft.democracyLib.api.dialog.DialogBody;
import net.democracycraft.democracyLib.api.dialog.DialogButton;
import net.democracycraft.democracyLib.api.dialog.DialogButtonHandler;
import net.democracycraft.democracyLib.api.dialog.DialogInput;
import net.democracycraft.democracyLib.api.dialog.factory.DialogContext;
import net.democracycraft.democracyLib.api.dialog.factory.DialogFactory;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.replay.Replay;
import net.democracycraft.homelandSecurity.api.gameplay.replay.ReplayState;
import net.democracycraft.homelandSecurity.api.gameplay.replay.camera.CameraController;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.democracycraft.homelandSecurity.internal.data.config.game.ReplayConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.replay.ReplaySettingsMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.HomelandSecurityMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.replay.InvestigationReplayImp;
import net.democracycraft.homelandSecurity.internal.gameplay.replay.camera.ReplayCameraPermissions;
import net.democracycraft.homelandSecurity.internal.util.message.MessageKeys;
import net.democracycraft.homelandSecurity.internal.util.message.Messages;
import net.kyori.adventure.text.event.ClickCallback;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

/**
 * The replay settings screen a bare {@code /hs replay} opens for somebody already watching one.
 * <p>
 * Every control goes through exactly the call its chat form makes - {@code play()},
 * {@code reverse()}, {@code setSpeedMultiplier(...)}, the camera controller's
 * {@code freecam}/{@code lockToPath} - so the menu can never do something the commands cannot.
 * Pausing the replay and telling the other viewers happens in {@code ReplayCommand}, before this
 * menu is built; the {@link #open} here only builds and shows, so a button that reopens the menu
 * to display its effect does not pause the replay again or spam the room.
 * <p>
 * Buttons that do not apply are not rendered at all (the provider returns null): resume while the
 * replay sits frozen at its end - the status line says so, and only reverse leaves that state -
 * and the camera pair for anyone not seated behind the camera with the free-camera permission.
 * Of that pair only the honest half shows: freecam while riding the path, lockcam while flying
 * free. Every handler re-resolves the replay and re-checks its gate before acting, because the
 * dialog sits on screen while the world changes and a click is client input.
 * <p>
 * The speed slider's bounds are read from the live {@link ReplayConfig} when the dialog is built,
 * never captured: {@code /hs reload} swaps that instance, and the slider must always offer the
 * same range {@code /hs replay speed} accepts.
 */
@Dialog
public class ReplaySettingsMenu extends HomelandSecurityMenu<ReplaySettingsMenuConfig> {

    private static final String SPEED_INPUT = "replay_speed";

    private final HomelandSecurity plugin;
    private final Player viewer;

    public ReplaySettingsMenu(
            @NotNull HomelandSecurity plugin,
            @NotNull Player viewer,
            @NotNull ReplaySettingsMenuConfig config
    ) {
        super(config);
        this.plugin = plugin;
        this.viewer = viewer;
    }

    /**
     * Builds the menu against the viewer's replay as it stands right now and shows it. Safe to
     * call again as a refresh after a button changed something: it pauses nothing and notifies
     * nobody - that belongs to the command that opened the menu in the first place. A viewer who
     * has meanwhile left the replay gets the same refusal the commands give instead of a screen
     * full of controls wired to nothing.
     */
    public static void open(@NotNull HomelandSecurity plugin, @NotNull Player viewer) {
        if (viewedReplay(plugin, viewer) == null) {
            Messages.send(viewer, MessageKeys.REPLAY_NOT_VIEWING);
            return;
        }
        ReplaySettingsMenuConfig config = new ReplaySettingsMenuConfig(plugin.getReplaySettingsMenuConfig());
        ReplaySettingsMenu menu = new ReplaySettingsMenu(plugin, viewer, config);

        io.papermc.paper.dialog.Dialog dialog = DialogFactory.create(menu);
        if (dialog != null) {
            viewer.showDialog(dialog);
        }
    }

    /** State, direction and speed as they are at build time - a reopen is what refreshes them. */
    @DialogBody(id = "status", order = 1)
    public PlainMessageDialogBody getStatusBody() {
        Replay replay = currentReplay();
        Map<String, String> values = new HashMap<>();
        values.put("%state%", config.stateLabel(replay == null ? null : replay.getState()));
        values.put("%direction%", config.directionLabel(replay == null ? null : replay.getDirection()));
        values.put("%speed%", replay == null ? "" : formatMultiplier(replay.getSpeedMultiplier()));
        return io.papermc.paper.registry.data.dialog.body.DialogBody
                .plainMessage(config.getStatusText(values), config.getStatusTextWidth());
    }

    /**
     * Playback speed, bounded by the live replay config - the same clamp {@code /hs replay speed}
     * applies - and starting from the speed the replay is actually at.
     */
    @DialogInput(id = SPEED_INPUT, order = 1)
    public io.papermc.paper.registry.data.dialog.input.DialogInput getSpeedInput() {
        ReplayConfig replayConfig = plugin.getReplayConfig();
        float minimum = (float) replayConfig.minSpeedMultiplier();
        float maximum = (float) replayConfig.getMaxSpeedMultiplier();

        Replay replay = currentReplay();
        // Clamped for the one case where a reload narrowed the bounds under a running replay; an
        // initial outside the range would keep the slider from rendering at all.
        float current = replay == null
                ? minimum
                : (float) replayConfig.clampSpeed(replay.getSpeedMultiplier());

        return io.papermc.paper.registry.data.dialog.input.DialogInput.numberRange(
                        SPEED_INPUT,
                        config.getSpeedInputLabel(),
                        minimum,
                        maximum
                ).width(config.getSpeedInputWidth())
                .labelFormat("%s: %s")
                .initial(current)
                .step(config.getSpeedInputStep())
                .build();
    }

    /** Hidden at the frozen end: {@code play()} cannot leave FINISHED, and the status line says why. */
    @DialogButton(id = "resume", order = 1)
    public @Nullable ActionButton.Builder getResumeButton() {
        Replay replay = currentReplay();
        if (replay == null || replay.getState() == ReplayState.FINISHED) {
            return null;
        }
        return ActionButton.builder(config.getResumeButton())
                .width(config.getResumeButtonWidth());
    }

    @DialogButtonHandler(buttonId = "resume")
    public void handleResume(@NotNull DialogContext context) {
        if (!(context.getAudience() instanceof Player player)) return;
        Replay replay = viewedReplay(plugin, player);
        if (replay == null) {
            Messages.send(player, MessageKeys.REPLAY_NOT_VIEWING);
            return;
        }
        // The replay may have run out while the menu sat on screen; the click closes the dialog,
        // so the refusal lands in a visible chat box - same wording as /hs replay resume.
        if (replay.getState() == ReplayState.FINISHED) {
            Messages.send(player, MessageKeys.REPLAY_FINISHED);
            return;
        }
        replay.play();
        Messages.send(player, MessageKeys.REPLAY_RESUMED);
    }

    @DialogButton(id = "reverse", order = 2)
    public @Nullable ActionButton.Builder getReverseButton() {
        if (currentReplay() == null) {
            return null;
        }
        return ActionButton.builder(config.getReverseButton())
                .width(config.getReverseButtonWidth());
    }

    @DialogButtonHandler(buttonId = "reverse")
    public void handleReverse(@NotNull DialogContext context) {
        if (!(context.getAudience() instanceof Player player)) return;
        Replay replay = viewedReplay(plugin, player);
        if (replay == null) {
            Messages.send(player, MessageKeys.REPLAY_NOT_VIEWING);
            return;
        }
        replay.reverse();
        // Reopened rather than confirmed in chat: the fresh status line is the honest read-back,
        // and reverse also sets a paused replay playing, which the player should see stated.
        open(plugin, player);
    }

    /** Only while riding the path - flying free, the honest offer is {@code lockcam}. */
    @DialogButton(id = "freecam", order = 3)
    public @Nullable ActionButton.Builder getFreecamButton() {
        CameraController controller = seatedCameraController(plugin, viewer);
        if (controller == null || controller.isFreecam(viewer.getUniqueId())) {
            return null;
        }
        return ActionButton.builder(config.getFreecamButton())
                .width(config.getFreecamButtonWidth());
    }

    @DialogButtonHandler(buttonId = "freecam")
    public void handleFreecam(@NotNull DialogContext context) {
        if (!(context.getAudience() instanceof Player player)) return;
        CameraController controller = seatedCameraController(plugin, player);
        if (controller == null) {
            Messages.send(player, MessageKeys.REPLAY_CAMERA_NOT_SEATED);
            return;
        }
        controller.freecam(player);
        Messages.send(player, MessageKeys.REPLAY_CAMERA_FREECAM);
    }

    /** The other half of the pair: only while flying free. */
    @DialogButton(id = "lockcam", order = 4)
    public @Nullable ActionButton.Builder getLockcamButton() {
        CameraController controller = seatedCameraController(plugin, viewer);
        if (controller == null || !controller.isFreecam(viewer.getUniqueId())) {
            return null;
        }
        return ActionButton.builder(config.getLockcamButton())
                .width(config.getLockcamButtonWidth());
    }

    @DialogButtonHandler(buttonId = "lockcam")
    public void handleLockcam(@NotNull DialogContext context) {
        if (!(context.getAudience() instanceof Player player)) return;
        CameraController controller = seatedCameraController(plugin, player);
        if (controller == null) {
            Messages.send(player, MessageKeys.REPLAY_CAMERA_NOT_SEATED);
            return;
        }
        controller.lockToPath(player);
        Messages.send(player, MessageKeys.REPLAY_CAMERA_LOCKED);
    }

    /**
     * Applies the slider through {@code setSpeedMultiplier}, which clamps to the configured
     * bounds exactly as {@code /hs replay speed} does, then reopens the menu - the refreshed
     * status line and slider show the speed that actually stuck, which is the same read-back the
     * command echoes into chat.
     */
    @DialogButton(id = "apply_speed", order = 5)
    public @Nullable ActionButton.Builder getApplySpeedButton() {
        if (currentReplay() == null) {
            return null;
        }
        return ActionButton.builder(config.getApplySpeedButton())
                .width(config.getApplySpeedButtonWidth())
                .action(DialogAction.customClick((response, audience) -> {
                    if (!(audience instanceof Player player)) return;
                    Replay replay = viewedReplay(plugin, player);
                    if (replay == null) {
                        Messages.send(player, MessageKeys.REPLAY_NOT_VIEWING);
                        return;
                    }
                    Float requested = response.getFloat(SPEED_INPUT);
                    if (requested != null) {
                        replay.setSpeedMultiplier(requested);
                    }
                    open(plugin, player);
                }, ClickCallback.Options.builder().build()));
    }

    /** Dismissal only. The replay stays as the other buttons left it - paused, unless resumed. */
    @DialogButton(id = "close", order = 6)
    public ActionButton.Builder getCloseButton() {
        return ActionButton.builder(config.getCloseButton())
                .width(config.getCloseButtonWidth());
    }

    private @Nullable Replay currentReplay() {
        return viewedReplay(plugin, viewer);
    }

    /** Null for a manager not built yet and for a player not inside a replay, alike. */
    private static @Nullable Replay viewedReplay(@NotNull HomelandSecurity plugin, @NotNull Player player) {
        if (!plugin.isReplayManagerReady()) {
            return null;
        }
        return plugin.getReplayManager().getReplayByViewer(player.getUniqueId());
    }

    /**
     * The camera controller this player is actually seated behind, or null: missing either replay
     * permission, no replay, a replay whose camera never seated them, or no controller at all.
     * The same ladder {@code ReplayCommand.seatedViewer} climbs, minus the chat refusals - here a
     * null simply keeps the camera buttons off the screen.
     */
    private static @Nullable CameraController seatedCameraController(
            @NotNull HomelandSecurity plugin,
            @NotNull Player player
    ) {
        if (!HomelandSecurityPermission.REPLAY.has(player)
                || !player.hasPermission(ReplayCameraPermissions.FREECAM)) {
            return null;
        }
        if (!(viewedReplay(plugin, player) instanceof InvestigationReplayImp<?> replayImp)) {
            return null;
        }
        CameraController controller = replayImp.getCameraRig().getController();
        if (controller == null || controller.getCamera(player.getUniqueId()).isEmpty()) {
            return null;
        }
        return controller;
    }

    /** {@code 2.0} reads as {@code 2} and {@code 1.50} as {@code 1.5} - as /hs replay speed echoes it. */
    private static @NotNull String formatMultiplier(double multiplier) {
        return BigDecimal.valueOf(multiplier).stripTrailingZeros().toPlainString();
    }
}
