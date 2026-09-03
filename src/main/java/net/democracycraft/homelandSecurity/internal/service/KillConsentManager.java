package net.democracycraft.homelandSecurity.internal.service;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.internal.util.StyledLog;
import net.democracycraft.homelandSecurity.internal.util.database.repo.modules.PlayerSettingsModule;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Per-player consent to being killed: while it is on, the player's death opens no case at all - no
 * crime scene, no clues, no search minigame, and so nobody to charge for it either, since a wanted
 * level is only ever awarded when a case is solved.
 * <p>
 * Off by default: a death is a crime until the person who died says otherwise. It is theirs alone
 * to give - only the victim's setting is read, never the killer's - which is what makes it consent
 * rather than an agreement two people have to remember to make.
 * <p>
 * The choice lives in the {@code player_settings} row next to performance mode and follows the
 * player across restarts and servers; the set here is only the runtime cache the death path reads.
 * Loaded on join, persisted on change - a failed save still leaves the choice standing for the
 * session, because the alternative is telling somebody they consented when they did not.
 */
public class KillConsentManager implements Listener {

    private final @NotNull HomelandSecurity plugin;
    private final @NotNull Set<UUID> consenting = ConcurrentHashMap.newKeySet();

    /** Lazily resolved: this manager is built before the database bootstrap exists. */
    private @Nullable PlayerSettingsModule settingsModule;

    public KillConsentManager(@NotNull HomelandSecurity plugin) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
    }

    /**
     * Whether this player has consented to being killed.
     * <p>
     * False for anybody the cache does not know, which is every offline player and every player
     * whose row failed to load. Both resolve the same way on purpose: not knowing that somebody
     * consented is not the same as knowing they did, and the safe answer is to open the case.
     */
    public boolean hasConsented(@NotNull UUID playerUniqueIdentifier) {
        return consenting.contains(playerUniqueIdentifier);
    }

    /**
     * Records the choice and persists it.
     *
     * @return true when the state actually changed
     */
    public boolean setConsenting(@NotNull Player player, boolean consented) {
        boolean changed = consented
                ? consenting.add(player.getUniqueId())
                : consenting.remove(player.getUniqueId());
        if (!changed) {
            return false;
        }

        persist(player.getUniqueId(), consented);
        return true;
    }

    /**
     * Restores the persisted choice when a player joins.
     * <p>
     * Nothing is seeded first: the default is no consent, which is what an absent cache entry
     * already means, so a slow row or a database that never answers leaves their deaths
     * investigated exactly as if they had never used the command.
     */
    @EventHandler
    public void onPlayerJoin(@NotNull PlayerJoinEvent event) {
        Player player = event.getPlayer();
        consenting.remove(player.getUniqueId());

        PlayerSettingsModule module = settingsModule();
        if (module == null) {
            return; // database not up: no consent stands for the session
        }

        module.getOrCreateSettings(player.getUniqueId())
                .thenAccept(settings -> {
                    if (!settings.isConsentToKills()) {
                        return;
                    }
                    // Guarded on still being online: a player who left while the row was in flight
                    // must not leave a stale entry behind for whoever holds that id next session.
                    if (player.isOnline()) {
                        consenting.add(player.getUniqueId());
                    }
                })
                .exceptionally(loadFailed -> {
                    StyledLog.warn(plugin.getComponentLogger(), "Settings",
                            "Failed to load the settings of " + player.getName() + ": " + loadFailed.getMessage());
                    return null;
                });
    }

    /** Only the cache: the row already holds the truth, and it reloads on the next join. */
    @EventHandler
    public void onPlayerQuit(@NotNull PlayerQuitEvent event) {
        consenting.remove(event.getPlayer().getUniqueId());
    }

    private void persist(@NotNull UUID playerUniqueIdentifier, boolean consented) {
        PlayerSettingsModule module = settingsModule();
        if (module == null) {
            return; // database not up: the choice still stands for this session
        }

        module.updateConsentToKills(playerUniqueIdentifier, consented)
                .exceptionally(saveFailed -> {
                    StyledLog.warn(plugin.getComponentLogger(), "Settings",
                            "Failed to persist the kill consent of " + playerUniqueIdentifier + ": " + saveFailed.getMessage());
                    return null;
                });
    }

    private @Nullable PlayerSettingsModule settingsModule() {
        if (settingsModule != null) {
            return settingsModule;
        }
        try {
            settingsModule = new PlayerSettingsModule(plugin.getDatabaseBootstrap().getPlayerSettingsDaoRepository());
            return settingsModule;
        } catch (IllegalStateException databaseNotUpYet) {
            return null;
        }
    }
}
