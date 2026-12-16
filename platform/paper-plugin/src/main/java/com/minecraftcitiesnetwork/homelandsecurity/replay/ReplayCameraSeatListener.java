package com.minecraftcitiesnetwork.homelandsecurity.replay;

import com.minecraftcitiesnetwork.homelandsecurity.api.replay.Replay;
import java.util.function.Supplier;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.ReplayManager;
import java.util.function.BooleanSupplier;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.camera.CameraController;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerMoveEvent;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;
import java.util.UUID;

/**
 * The camera seat's movement lock: a viewer riding the replay camera goes where the ride goes and
 * nowhere else, so every client-initiated position change is cancelled - which snaps their client
 * straight back. Looking around stays free; the ride owns the position, not the eyes.
 * <p>
 * Freecam lifts the lock by design - that mode <em>is</em> the player flying the camera - and
 * {@code lockcam} re-engages it by clearing the freecam flag this listener reads. The controller's
 * own per-tick moves are teleports carrying the {@code PluginTeleport} pass, which fire on
 * {@code PlayerTeleportEvent}'s handler list rather than this one - and the teleports a seated
 * viewer might try themselves are already refused for every replay viewer by
 * {@link ReplayEscapeListener}, seat or no seat.
 */
public final class ReplayCameraSeatListener implements Listener {

    private final @NotNull BooleanSupplier isReplayManagerReady;
    private final @NotNull Supplier<ReplayManager> replayManager;

    public ReplayCameraSeatListener(@NotNull BooleanSupplier isReplayManagerReady, @NotNull Supplier<ReplayManager> replayManager) {
        this.isReplayManagerReady = isReplayManagerReady;
        this.replayManager = replayManager;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onSeatedViewerMove(@NotNull PlayerMoveEvent event) {
        if (!event.hasChangedPosition()) {
            return; // rotation only - looking around is the one freedom the seat keeps
        }
        // The manager only exists after lateInit; a move before that cannot be a viewer's.
        if (!isReplayManagerReady.getAsBoolean()) {
            return;
        }
        Player player = event.getPlayer();
        Optional<Replay> viewed = replayManager.get().getReplayByViewer(player.getUniqueId());
        if (viewed.isEmpty() || !(viewed.orElseThrow() instanceof InvestigationReplayImp<?> replay)) {
            return;
        }
        Optional<CameraController> controller = replay.cameraRig().controller();
        if (controller.isEmpty()) {
            return;
        }
        UUID viewerUniqueIdentifier = player.getUniqueId();
        if (controller.orElseThrow().getCamera(viewerUniqueIdentifier).isEmpty()
                || controller.orElseThrow().isFreecam(viewerUniqueIdentifier)) {
            return;
        }
        // Spectating included on purpose: the client camera rides the actor, but the body must
        // stay put so leaving the spectate lands them where the seat is, not where they drifted.
        event.setCancelled(true);
    }
}
