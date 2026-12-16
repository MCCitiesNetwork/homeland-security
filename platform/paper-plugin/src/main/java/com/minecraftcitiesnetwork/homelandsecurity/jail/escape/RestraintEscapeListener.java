package com.minecraftcitiesnetwork.homelandsecurity.jail.escape;

import java.util.Optional;
import java.util.function.Supplier;
import com.minecraftcitiesnetwork.homelandsecurity.api.notification.JailNotificationService;
import com.minecraftcitiesnetwork.homelandsecurity.api.jail.JailProcessingManager;
import com.minecraftcitiesnetwork.homelandsecurity.text.Messages;
import com.minecraftcitiesnetwork.homelandsecurity.text.MessageKeys;
import com.minecraftcitiesnetwork.homelandsecurity.api.permission.HomelandSecurityPermission;
import com.minecraftcitiesnetwork.homelandsecurity.tool.item.HandCuffsImp;
import com.minecraftcitiesnetwork.homelandsecurity.util.PluginTeleport;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.jetbrains.annotations.NotNull;
import com.minecraftcitiesnetwork.homelandsecurity.jail.JailingSettings;

/**
 * Blocks the escape teleports of restrained players: cuffed, or being processed in a processing
 * room. The same vectors the jail blocks - command teleports, ender pearls, chorus fruit, portals -
 * blocked by the same {@code exit-jail-via-*} switches, so an admin configures the policy once and
 * it covers every stage of custody.
 * <p>
 * Stricter than the jail's own listener on purpose: a prisoner is confined to a region, so only
 * teleports that leave it are blocked; a restrained player is bound to a <em>person</em>, so every
 * blocked-cause teleport is refused regardless of where it lands. Disconnecting, the one escape no
 * server can prevent, is handled separately by the custody disconnect flow.
 */
public final class RestraintEscapeListener implements Listener {

    private final @NotNull Supplier<JailProcessingManager> jailProcessingManager;
    private final @NotNull Supplier<JailNotificationService> jailNotificationService;
    private final @NotNull Supplier<JailingSettings> jailingConfig;

    public RestraintEscapeListener(@NotNull Supplier<JailProcessingManager> jailProcessingManager,
            @NotNull Supplier<JailNotificationService> jailNotificationService, @NotNull Supplier<JailingSettings> jailingConfig) {
        this.jailProcessingManager = jailProcessingManager;
        this.jailNotificationService = jailNotificationService;
        this.jailingConfig = jailingConfig;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onRestrainedTeleport(@NotNull PlayerTeleportEvent event) {
        Player player = event.getPlayer();

        // Our own systems teleport restrained players on purpose - delivering a processed suspect
        // to their jail, snapping a dragged player back to the officer. Those carry the pass;
        // everything else with a PLUGIN cause is somebody else's teleport and stays blocked.
        if (PluginTeleport.isPerforming(player.getUniqueId())) {
            return;
        }

        boolean cuffed = HandCuffsImp.isCuffedNow(player.getUniqueId());
        boolean processed = jailProcessingManager.get().isBeingProcessed(player);
        if (!cuffed && !processed) {
            return;
        }

        Optional<JailingSettings> loaded = jailingConfig();
        if (loaded.isEmpty()) {
            return;
        }
        JailingSettings config = loaded.orElseThrow();
        if (config.isExitAllowed(event.getCause())) {
            return;
        }

        // The same staff escape hatch the jail honours, notified the same way so an accidental
        // bypass is visible to whoever used it.
        if (HomelandSecurityPermission.JAIL_EXIT_BYPASS.has(player)) {
            jailNotificationService.get().notifyExitBypassed(player, event.getCause());
            return;
        }

        event.setCancelled(true);
        Messages.send(player, cuffed ? MessageKeys.JAIL_NO_TELEPORT_CUFFED : MessageKeys.JAIL_NO_TELEPORT_PROCESSING);
    }

    private @NotNull Optional<JailingSettings> jailingConfig() {
        try {
            return Optional.of(jailingConfig.get());
        } catch (IllegalStateException notLoadedYet) {
            return Optional.empty();
        }
    }
}
