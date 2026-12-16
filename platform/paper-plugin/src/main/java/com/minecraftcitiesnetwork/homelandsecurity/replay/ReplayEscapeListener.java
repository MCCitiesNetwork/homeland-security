package com.minecraftcitiesnetwork.homelandsecurity.replay;

import java.util.function.Supplier;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.ReplayManager;
import java.util.function.BooleanSupplier;
import com.minecraftcitiesnetwork.homelandsecurity.util.PluginTeleport;
import com.minecraftcitiesnetwork.homelandsecurity.text.MessageKeys;
import com.minecraftcitiesnetwork.homelandsecurity.text.Messages;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.jetbrains.annotations.NotNull;

/**
 * Blocks the teleports of replay viewers. A viewer stands wherever the replay put them, in
 * whatever gamemode the config chose - a {@code /home} or an ender pearl from inside a replay
 * would carry that state out into the world. The manager's own moves - the join teleport, the
 * restore - carry the {@link PluginTeleport} pass and go through; everything else is refused and
 * told how to leave properly.
 */
public final class ReplayEscapeListener implements Listener {

    private final @NotNull BooleanSupplier isReplayManagerReady;
    private final @NotNull Supplier<ReplayManager> replayManager;

    public ReplayEscapeListener(@NotNull BooleanSupplier isReplayManagerReady, @NotNull Supplier<ReplayManager> replayManager) {
        this.isReplayManagerReady = isReplayManagerReady;
        this.replayManager = replayManager;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onReplayViewerTeleport(@NotNull PlayerTeleportEvent event) {
        Player player = event.getPlayer();

        // The manager only exists after lateInit; a teleport before that cannot be a viewer's.
        if (!isReplayManagerReady.getAsBoolean()) {
            return;
        }
        if (!replayManager.get().isViewing(player.getUniqueId())) {
            return;
        }
        if (PluginTeleport.isPerforming(player.getUniqueId())) {
            return;
        }

        event.setCancelled(true);
        Messages.send(player, MessageKeys.REPLAY_NO_TELEPORT);
    }
}
