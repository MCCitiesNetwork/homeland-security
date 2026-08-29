package net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.jail;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.Region;
import net.democracycraft.homelandSecurity.api.gameplay.jail.JailingManager;
import net.democracycraft.homelandSecurity.api.gameplay.region.PoliceFlagType;
import net.democracycraft.homelandSecurity.internal.util.PluginTeleport;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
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
public class JailSentenceListener implements Listener {

    private final @NotNull HomelandSecurity plugin;

    public JailSentenceListener(@NotNull HomelandSecurity plugin) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
    }

    @EventHandler
    public void onPlayerJoin(@NotNull PlayerJoinEvent event) {
        Player player = event.getPlayer();
        JailingManager jailingManager = plugin.getJailingManager();

        jailingManager.getFugitiveManager()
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
                            .map(row -> row.getJailRegionIdentifier() != null ? row.getJailRegionIdentifier() : "unknown")
                            .orElse("unknown");

                    // A jailed player who is not a fugitive belongs inside their facility: fugitive
                    // status is set when and only when they leave the police region, so being jailed
                    // without it means they either logged out inside - the teleport is a no-op worth
                    // nothing - or they were sentenced while offline (admin jail, custody disconnect)
                    // and this is what actually delivers them to the jail they were given.
                    sendToSentencedFacility(player, jailRegionIdentifier);

                    plugin.getJailNotificationService()
                            .notifyRemainingOnJoin(player, remaining.getAsLong(), jailRegionIdentifier);
                }))
                .exceptionally(throwable -> {
                    plugin.getComponentLogger().warn(Component.text()
                            .append(Component.text("[Jail] ", NamedTextColor.GOLD))
                            .append(Component.text("Failed to restore jail state for ", NamedTextColor.GRAY))
                            .append(Component.text(player.getName(), NamedTextColor.YELLOW))
                            .append(Component.text(": " + throwable.getMessage(), NamedTextColor.RED))
                            .build());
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
            plugin.getPoliceRegionManager()
                    .getPoliceRegions(PoliceFlagType.JAIL)
                    .stream()
                    .filter(region -> region.getIdentifier().equalsIgnoreCase(jailRegionIdentifier))
                    .findFirst()
                    .flatMap(Region::getTeleportFlagLocation)
                    .ifPresent(destination -> PluginTeleport
                            .perform(player, destination));
        } catch (IllegalStateException notReady) {
            // region manager still booting: the serving task and escape listener cover the gap
        }
    }

    @EventHandler
    public void onPlayerQuit(@NotNull PlayerQuitEvent event) {
        // No-op for players without an active sentence.
        plugin.getJailingManager().pauseSentence(event.getPlayer().getUniqueId());
    }
}
