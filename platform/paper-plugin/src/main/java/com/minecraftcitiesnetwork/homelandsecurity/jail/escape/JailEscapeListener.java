package com.minecraftcitiesnetwork.homelandsecurity.jail.escape;

import com.minecraftcitiesnetwork.homelandsecurity.api.profile.PlayerNames;
import java.util.logging.Logger;
import org.bukkit.plugin.Plugin;
import com.minecraftcitiesnetwork.homelandsecurity.api.region.RegionService;
import com.minecraftcitiesnetwork.homelandsecurity.api.region.PoliceRegionManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.notification.JailNotificationService;
import java.util.function.Supplier;
import com.minecraftcitiesnetwork.homelandsecurity.api.jail.JailingManager;
import com.minecraftcitiesnetwork.homelandsecurity.util.StyledLog;
import com.minecraftcitiesnetwork.homelandsecurity.api.region.Region;
import com.minecraftcitiesnetwork.homelandsecurity.api.region.PoliceFlagType;
import com.minecraftcitiesnetwork.homelandsecurity.api.permission.HomelandSecurityPermission;
import com.minecraftcitiesnetwork.homelandsecurity.util.PluginTeleport;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.jetbrains.annotations.NotNull;

import java.util.EnumSet;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import com.minecraftcitiesnetwork.homelandsecurity.jail.JailingSettings;
import com.minecraftcitiesnetwork.homelandsecurity.jail.ServingRegions;

/**
 * Blocks non-physical escapes from jail while a sentence is being served.
 * <p>
 * Escaping on foot is legitimate roleplay (and makes the player a fugitive); leaving through
 * teleports — commands, ender pearls, chorus fruit, portals — is not, unless the jailing config
 * explicitly allows that method. Dying is counteracted rather than canceled: the respawn is
 * redirected back to the jail. Players with the exit-bypass permission are never blocked, but
 * every bypass is notified and logged so it cannot happen invisibly.
 */
public final class JailEscapeListener implements Listener {

    /** Nobody brought them in - they died. Recorded the way the sentence clock records itself. */
    private static final @NotNull String RESPAWN_RECAPTURE_ACTOR = PlayerNames.SYSTEM_ACTOR_PREFIX + "recapture";

    private final @NotNull Plugin plugin;
    private final @NotNull Logger logger;
    private final @NotNull Supplier<JailingManager> jailingManager;
    private final @NotNull Supplier<JailNotificationService> jailNotificationService;
    private final @NotNull Supplier<PoliceRegionManager> policeRegionManager;
    private final @NotNull Supplier<RegionService> regionService;
    private final @NotNull Supplier<JailingSettings> jailingConfig;

    /**
     * Teleport causes without a config toggle (future Paper additions), warned once each so the
     * missing key surfaces instead of being silently blocked forever.
     */
    private final @NotNull Set<PlayerTeleportEvent.TeleportCause> warnedUnmappedCauses = EnumSet.noneOf(PlayerTeleportEvent.TeleportCause.class);

    public JailEscapeListener(@NotNull Plugin plugin, @NotNull Logger logger, @NotNull Supplier<JailingManager> jailingManager,
            @NotNull Supplier<JailNotificationService> jailNotificationService, @NotNull Supplier<PoliceRegionManager> policeRegionManager,
            @NotNull Supplier<RegionService> regionService, @NotNull Supplier<JailingSettings> jailingConfig) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.logger = logger;
        this.jailingManager = jailingManager;
        this.jailNotificationService = jailNotificationService;
        this.policeRegionManager = policeRegionManager;
        this.regionService = regionService;
        this.jailingConfig = jailingConfig;
    }

    @EventHandler(ignoreCancelled = true)
    public void onPlayerTeleport(@NotNull PlayerTeleportEvent event) {
        Player player = event.getPlayer();

        // This plugin's own teleports (jail delivery, solitary recapture, release point) carry the
        // pass; foreign plugin-cause teleports do not and stay subject to the toggles.
        if (PluginTeleport.isPerforming(player.getUniqueId())) {
            return;
        }

        long remainingMs = jailingManager.get()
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
            jailNotificationService.get().notifyExitBypassed(player, cause);
            StyledLog.info(logger, "Jail",
                    player.getName() + " bypassed the jail exit block (cause " + cause.name() + ", to " + destination.getWorld().getName() + " "
                            + destination.getBlockX() + "," + destination.getBlockY() + "," + destination.getBlockZ() + ")");
            return;
        }

        Optional<JailingSettings> loaded = jailingConfig();
        if (loaded.isPresent()) {
            JailingSettings config = loaded.orElseThrow();
            if (config.isExitAllowed(cause)) {
                return;
            }
            if (!config.hasToggleFor(cause) && warnedUnmappedCauses.add(cause)) {
                StyledLog.warn(logger, "Jail",
                        "Teleport cause " + cause.name() + " has no exit-jail-via config key; blocking it by default. Consider adding a toggle.");
            }
        }
        // Config unavailable -> fail closed: every non-physical exit stays blocked.

        event.setCancelled(true);
        jailNotificationService.get().notifyExitBlocked(player, cause, remainingMs);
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
        if (jailingManager.get().getRemainingSentenceMs(player.getUniqueId()).orElse(0L) <= 0) {
            return;
        }
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (player.isOnline()) {
                jailingManager.get().fugitiveManager().scanFugitive(player);
            }
        });
    }

    @EventHandler
    public void onPlayerRespawn(@NotNull PlayerRespawnEvent event) {
        Optional<JailingSettings> loaded = jailingConfig();
        if (loaded.isEmpty()) {
            return;
        }
        JailingSettings config = loaded.orElseThrow();
        if (!config.returnToJailOnRespawn()) {
            return;
        }

        Player player = event.getPlayer();
        var activeSentence = jailingManager.get().getActiveSentence(player.getUniqueId());
        if (activeSentence.isEmpty()
                || jailingManager.get().getRemainingSentenceMs(player.getUniqueId()).orElse(0L) <= 0) {
            return;
        }

        Optional<String> jailRegion = activeSentence.flatMap(row -> row.jailRegionIdentifier());
        if (jailRegion.isEmpty()) {
            return;
        }
        String jailRegionIdentifier = jailRegion.orElseThrow();

        if (jailingManager.get().fugitiveManager().isFugitive(player)) {
            recaptureFugitiveOnRespawn(event, player, jailRegionIdentifier);
            return;
        }

        // Death cannot be canceled, so the escape is counteracted: respawn back at the jail.
        findServingRegionTeleport(jailRegionIdentifier)
                .ifPresent(event::setRespawnLocation);
    }

    /**
     * A dead fugitive is back in custody: they respawn in the solitary confinement bound to their
     * jail, falling back to the jail itself when none is bound.
     * <p>
     * The booking goes through {@code recaptureFugitive}, the same one a cuffed recapture gets.
     * Clearing the flag and resuming the clock here instead would leave the escape charge
     * outstanding, and dying while chased is the commonest way back into custody - so the prisoner
     * would finish the sentence and be arrested for the escape as they walked out.
     */
    private void recaptureFugitiveOnRespawn(@NotNull PlayerRespawnEvent event, @NotNull Player player, @NotNull String jailRegionIdentifier) {
        Optional<Location> respawnTarget = findJailRegion(jailRegionIdentifier)
                .flatMap(jail -> jailingManager.get().findSolitaryConfinementForJail(jail))
                .flatMap(Region::teleportFlagLocation)
                .or(() -> findServingRegionTeleport(jailRegionIdentifier));

        if (respawnTarget.isEmpty()) {
            return; // nowhere to put them; the escape continues as if the redirect were disabled
        }

        event.setRespawnLocation(respawnTarget.get());

        String reason = jailingConfig().map(JailingSettings::recaptureOnDeathReason).orElse("Recaptured after dying at large");
        jailingManager.get().recaptureFugitive(player, RESPAWN_RECAPTURE_ACTOR, reason);
    }

    private @NotNull Optional<Region> findJailRegion(@NotNull String jailRegionIdentifier) {
        for (Region region : policeRegionManager.get().getPoliceRegions(PoliceFlagType.JAIL)) {
            if (region.identifier().equalsIgnoreCase(jailRegionIdentifier)) {
                return Optional.of(region);
            }
        }
        return Optional.empty();
    }

    private boolean isInsideServingRegion(@NotNull Location location) {
        return ServingRegions.contains(regionService, policeRegionManager, location);
    }

    private @NotNull Optional<Location> findServingRegionTeleport(@NotNull String regionIdentifier) {
        PoliceRegionManager regions = policeRegionManager.get();
        return ServingRegions.types().stream()
                .flatMap(type -> regions.getPoliceRegions(type).stream())
                .filter(region -> region.identifier().equalsIgnoreCase(regionIdentifier))
                .findFirst()
                .flatMap(Region::teleportFlagLocation);
    }

    private @NotNull Optional<JailingSettings> jailingConfig() {
        try {
            return Optional.of(jailingConfig.get());
        } catch (IllegalStateException notLoaded) {
            return Optional.empty();
        }
    }
}
