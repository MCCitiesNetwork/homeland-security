package net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.jail;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.Region;
import net.democracycraft.homelandSecurity.api.gameplay.region.PoliceFlagType;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.democracycraft.homelandSecurity.internal.data.config.game.JailingConfig;
import net.democracycraft.homelandSecurity.internal.util.PluginTeleport;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Blocks non-physical escapes from jail while a sentence is being served.
 * <p>
 * Escaping on foot is legitimate roleplay (and makes the player a fugitive); leaving through
 * teleports — commands, ender pearls, chorus fruit, portals — is not, unless the jailing config
 * explicitly allows that method. Dying is counteracted rather than canceled: the respawn is
 * redirected back to the jail. Players with the exit-bypass permission are never blocked, but
 * every bypass is notified and logged so it cannot happen invisibly.
 */
public class JailEscapeListener implements Listener {

    /**
     * Region types a sentence is served in — the areas a prisoner may not teleport out of.
     */
    private static final Set<PoliceFlagType> SERVING_REGION_TYPES = EnumSet.of(
            PoliceFlagType.JAIL,
            PoliceFlagType.SOLITARY_CONFINEMENT,
            PoliceFlagType.JAIL_MINE
    );

    private final @NotNull HomelandSecurity plugin;

    /**
     * Teleport causes without a config toggle (future Paper additions), warned once each so the
     * missing key surfaces instead of being silently blocked forever.
     */
    private final Set<PlayerTeleportEvent.TeleportCause> warnedUnmappedCauses = EnumSet.noneOf(PlayerTeleportEvent.TeleportCause.class);

    public JailEscapeListener(@NotNull HomelandSecurity plugin) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
    }

    @EventHandler(ignoreCancelled = true)
    public void onPlayerTeleport(@NotNull PlayerTeleportEvent event) {
        Player player = event.getPlayer();

        // This plugin's own teleports (jail delivery, solitary recapture, release point) carry the
        // pass; foreign plugin-cause teleports do not and stay subject to the toggles.
        if (PluginTeleport.isPerforming(player.getUniqueId())) {
            return;
        }

        long remainingMs = plugin.getJailingManager()
                .getRemainingSentenceMs(player.getUniqueId())
                .orElse(0L);
        if (remainingMs <= 0) {
            return;
        }

        Location destination = event.getTo();
        if (!isInsideServingRegion(event.getFrom()) || isInsideServingRegion(destination)) {
            return;
        }

        PlayerTeleportEvent.TeleportCause cause = event.getCause();

        if (HomelandSecurityPermission.JAIL_EXIT_BYPASS.has(player)) {
            plugin.getJailNotificationService().notifyExitBypassed(player, cause);
            plugin.getComponentLogger().info(Component.text()
                    .append(Component.text("[Jail] ", NamedTextColor.GOLD))
                    .append(Component.text(player.getName(), NamedTextColor.YELLOW))
                    .append(Component.text(" bypassed the jail exit block (cause ", NamedTextColor.GRAY))
                    .append(Component.text(cause.name(), NamedTextColor.YELLOW))
                    .append(Component.text(", to " + destination.getWorld().getName()
                            + " " + destination.getBlockX() + "," + destination.getBlockY() + "," + destination.getBlockZ() + ")", NamedTextColor.GRAY))
                    .build());
            return;
        }

        JailingConfig config = jailingConfig();
        if (config != null) {
            if (config.isExitAllowed(cause)) {
                return;
            }
            if (!config.hasToggleFor(cause) && warnedUnmappedCauses.add(cause)) {
                plugin.getComponentLogger().warn(Component.text()
                        .append(Component.text("[Jail] ", NamedTextColor.GOLD))
                        .append(Component.text("Teleport cause ", NamedTextColor.GRAY))
                        .append(Component.text(cause.name(), NamedTextColor.YELLOW))
                        .append(Component.text(" has no exit-jail-via config key; blocking it by default. Consider adding a toggle.", NamedTextColor.GRAY))
                        .build());
            }
        }
        // Config unavailable -> fail closed: every non-physical exit stays blocked.

        event.setCancelled(true);
        plugin.getJailNotificationService().notifyExitBlocked(player, cause, remainingMs);
    }

    /**
     * A teleport that does move a serving prisoner re-checks their fugitive status next tick.
     * <p>
     * Walking across the jail border is caught by the region engine's enter and exit events, but a
     * teleport is a position jump the packet stream does not owe us a border crossing for - so an
     * allowed-cause, bypassed or foreign teleport out of jail could otherwise leave the prisoner
     * jailed, outside, and unflagged. The scan applies the same rule movement does: jailed and
     * outside means fugitive; back inside means recaptured.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onServingTeleportLanded(@NotNull PlayerTeleportEvent event) {
        Player player = event.getPlayer();
        if (plugin.getJailingManager().getRemainingSentenceMs(player.getUniqueId()).orElse(0L) <= 0) {
            return;
        }
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (player.isOnline()) {
                plugin.getJailingManager().getFugitiveManager().scanFugitive(player);
            }
        });
    }

    @EventHandler
    public void onPlayerRespawn(@NotNull PlayerRespawnEvent event) {
        JailingConfig config = jailingConfig();
        if (config == null || !config.isReturnToJailOnRespawn()) {
            return;
        }

        Player player = event.getPlayer();
        var activeSentence = plugin.getJailingManager().getActiveSentence(player.getUniqueId());
        if (activeSentence.isEmpty()
                || plugin.getJailingManager().getRemainingSentenceMs(player.getUniqueId()).orElse(0L) <= 0) {
            return;
        }

        String jailRegionIdentifier = activeSentence.get().getJailRegionIdentifier();
        if (jailRegionIdentifier == null) {
            return;
        }

        if (plugin.getJailingManager().getFugitiveManager().isFugitive(player)) {
            recaptureFugitiveOnRespawn(event, player, jailRegionIdentifier);
            return;
        }

        // Death cannot be canceled, so the escape is counteracted: respawn back at the jail.
        findServingRegionTeleport(jailRegionIdentifier)
                .ifPresent(event::setRespawnLocation);
    }

    /**
     * A dead fugitive is back in custody: they respawn in the solitary confinement bound to their
     * jail (falling back to the jail itself when none is bound), the fugitive flag is cleared —
     * this is a recapture — and their sentence clock resumes.
     */
    private void recaptureFugitiveOnRespawn(@NotNull PlayerRespawnEvent event, @NotNull Player player, @NotNull String jailRegionIdentifier) {
        Optional<Location> respawnTarget = findJailRegion(jailRegionIdentifier)
                .flatMap(jail -> plugin.getJailingManager().findSolitaryConfinementForJail(jail))
                .flatMap(Region::getTeleportFlagLocation)
                .or(() -> findServingRegionTeleport(jailRegionIdentifier));

        if (respawnTarget.isEmpty()) {
            return; // nowhere to put them; the escape continues as if the redirect were disabled
        }

        event.setRespawnLocation(respawnTarget.get());

        plugin.getJailingManager().getFugitiveManager().clearFugitive(player)
                .exceptionally(ex -> {
                    plugin.getComponentLogger().warn(Component.text()
                            .append(Component.text("[Jail] ", NamedTextColor.GOLD))
                            .append(Component.text("Failed to persist respawn recapture of ", NamedTextColor.GRAY))
                            .append(Component.text(player.getName(), NamedTextColor.YELLOW))
                            .append(Component.text(": " + ex.getMessage(), NamedTextColor.RED))
                            .build());
                    return null;
                });
        plugin.getJailingManager().resumeSentence(player.getUniqueId());
    }

    private @NotNull Optional<Region> findJailRegion(@NotNull String jailRegionIdentifier) {
        for (Region region : plugin.getPoliceRegionManager().getPoliceRegions(PoliceFlagType.JAIL)) {
            if (region.getIdentifier().equalsIgnoreCase(jailRegionIdentifier)) {
                return Optional.of(region);
            }
        }
        return Optional.empty();
    }

    private boolean isInsideServingRegion(@NotNull Location location) {
        for (Region region : plugin.getRegionService().getRegionsAt(location.getBlock())) {
            for (PoliceFlagType type : SERVING_REGION_TYPES) {
                if (plugin.getPoliceRegionManager().isPoliceRegionOfType(region, type)) {
                    return true;
                }
            }
        }
        return false;
    }

    private @NotNull Optional<Location> findServingRegionTeleport(@NotNull String regionIdentifier) {
        for (PoliceFlagType type : SERVING_REGION_TYPES) {
            for (Region region : plugin.getPoliceRegionManager().getPoliceRegions(type)) {
                if (region.getIdentifier().equalsIgnoreCase(regionIdentifier)) {
                    return region.getTeleportFlagLocation();
                }
            }
        }
        return Optional.empty();
    }

    private @Nullable JailingConfig jailingConfig() {
        try {
            return plugin.getJailingConfig();
        } catch (IllegalStateException notLoaded) {
            return null;
        }
    }
}
