package com.minecraftcitiesnetwork.homelandsecurity.jail;

import java.util.logging.Logger;
import org.bukkit.plugin.Plugin;
import com.minecraftcitiesnetwork.homelandsecurity.api.region.PoliceRegionManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.notification.JailNotificationService;
import java.util.function.Supplier;
import com.minecraftcitiesnetwork.homelandsecurity.util.StyledLog;
import com.minecraftcitiesnetwork.homelandsecurity.api.region.Region;
import com.minecraftcitiesnetwork.homelandsecurity.api.jail.JailingManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.region.PoliceFlagType;
import com.minecraftcitiesnetwork.homelandsecurity.util.PluginTeleport;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;

/**
 * Pauses and resumes jail sentences at the session boundary — the sentence clock only runs while
 * the prisoner is online (and not a fugitive).
 * <p>
 * The join flow deliberately chains on the fugitive restore: whether the sentence resumes depends
 * on the persisted fugitive flag, so deciding before the restore completes would race it.
 */
public final class JailSentenceListener implements Listener {

    private final @NotNull Plugin plugin;
    private final @NotNull Logger logger;
    private final @NotNull Supplier<JailingManager> jailingManagerSupplier;
    private final @NotNull Supplier<JailNotificationService> jailNotificationService;
    private final @NotNull Supplier<PoliceRegionManager> policeRegionManager;

    public JailSentenceListener(@NotNull Plugin plugin, @NotNull Logger logger, @NotNull Supplier<JailingManager> jailingManagerSupplier,
            @NotNull Supplier<JailNotificationService> jailNotificationService, @NotNull Supplier<PoliceRegionManager> policeRegionManager) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.logger = logger;
        this.jailingManagerSupplier = jailingManagerSupplier;
        this.jailNotificationService = jailNotificationService;
        this.policeRegionManager = policeRegionManager;
    }

    @EventHandler
    public void onPlayerJoin(@NotNull PlayerJoinEvent event) {
        Player player = event.getPlayer();
        JailingManager jailingManager = jailingManagerSupplier.get();

        // Belongings settle independently of the sentence clock: a prisoner sentenced while
        // offline is searched now, and one freed while offline collects now. Neither waits on the
        // fugitive restore below, because neither depends on it.
        if (jailingManager instanceof JailingManagerImp jailingManagerImp) {
            jailingManagerImp.inventoryVault().settleOnJoin(player);
        }

        jailingManager.fugitiveManager()
                .restoreFugitive(player)
                .thenAccept(isFugitive -> plugin.getServer().getScheduler().runTask(plugin, () -> {
                    if (!player.isOnline()) {
                        return; // quit before the restore completed; resuming now would run the clock offline
                    }
                    if (isFugitive) {
                        return; // the clock stays paused until recapture
                    }

                    var remaining = jailingManager.getRemainingSentenceMs(player.getUniqueId());
                    if (remaining.isEmpty() || remaining.getAsLong() <= 0) {
                        // Freed while they were away - a sentence runs out, or staff release them,
                        // without waiting for them to be here. Checked by where they are rather than
                        // by a pending flag, so it also frees anyone a restart left inside a cell.
                        if (jailingManager.isInJailRegion(player)) {
                            jailingManager.teleportToReleasePoint(player);
                        }
                        return;
                    }

                    jailingManager.resumeSentence(player.getUniqueId());

                    String jailRegionIdentifier = jailingManager.getActiveSentence(player.getUniqueId())
                            .flatMap(row -> row.jailRegionIdentifier())
                            .orElse("unknown");

                    // A jailed player who is not a fugitive belongs inside their facility - but one
                    // who logged out already inside (their cell, solitary, anywhere the fugitive
                    // rule accepts) stays exactly where they are: re-delivering to the jail's
                    // teleport point would yank a solitary prisoner back into the general cell.
                    // Delivery is only for prisoners rejoining outside - sentenced while offline
                    // (admin jail, custody disconnect) - the same positions that would otherwise
                    // mark them fugitive.
                    if (!jailingManager.isInJailRegion(player)) {
                        sendToSentencedFacility(player, jailRegionIdentifier);
                    }

                    jailNotificationService.get()
                            .notifyRemainingOnJoin(player, remaining.getAsLong(), jailRegionIdentifier);
                }))
                .exceptionally(throwable -> {
                    StyledLog.warn(logger, "Jail", "Failed to restore jail state for " + player.getName(), throwable);
                    return null;
                });
    }

    /**
     * Teleports a sentenced player to the teleport point of the jail their sentence names.
     * <p>
     * Best effort: an unknown or teleport-less region leaves them where they are, and the escape
     * listener still confines them - a broken region flag must not crash a login.
     */
    private void sendToSentencedFacility(@NotNull Player player, @NotNull String jailRegionIdentifier) {
        try {
            policeRegionManager.get()
                    .getPoliceRegions(PoliceFlagType.JAIL)
                    .stream()
                    .filter(region -> region.identifier().equalsIgnoreCase(jailRegionIdentifier))
                    .findFirst()
                    .flatMap(Region::teleportFlagLocation)
                    .ifPresent(destination -> PluginTeleport
                            .perform(player, destination));
        } catch (IllegalStateException notReady) {
            // region manager still booting: the serving task and escape listener cover the gap
        }
    }

    @EventHandler
    public void onPlayerQuit(@NotNull PlayerQuitEvent event) {
        // No-op for players without an active sentence.
        jailingManagerSupplier.get().pauseSentence(event.getPlayer().getUniqueId());
    }
}
