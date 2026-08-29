package net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.jail;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.democracycraft.homelandSecurity.internal.data.config.game.JailingConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.tool.item.HandCuffsImp;
import net.democracycraft.homelandSecurity.internal.util.PluginTeleport;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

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
public class RestraintEscapeListener implements Listener {

    private final @NotNull HomelandSecurity plugin;

    public RestraintEscapeListener(@NotNull HomelandSecurity plugin) {
        this.plugin = plugin;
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
        boolean processed = plugin.getJailProcessingManager().isBeingProcessed(player);
        if (!cuffed && !processed) {
            return;
        }

        JailingConfig config = jailingConfig();
        if (config == null || config.isExitAllowed(event.getCause())) {
            return;
        }

        // The same staff escape hatch the jail honours, notified the same way so an accidental
        // bypass is visible to whoever used it.
        if (HomelandSecurityPermission.JAIL_EXIT_BYPASS.has(player)) {
            plugin.getJailNotificationService().notifyExitBypassed(player, event.getCause());
            return;
        }

        event.setCancelled(true);
        player.sendMessage(Component.text(
                cuffed ? "You cannot teleport while handcuffed." : "You cannot teleport while being processed.",
                NamedTextColor.RED));
    }

    private @Nullable JailingConfig jailingConfig() {
        try {
            return plugin.getJailingConfig();
        } catch (IllegalStateException notLoadedYet) {
            return null;
        }
    }
}
