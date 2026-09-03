package net.democracycraft.homelandSecurity.internal.service;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.corpse.EntityCorpse;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
import net.democracycraft.homelandSecurity.api.gameplay.scene.CrimeScene;
import net.democracycraft.homelandSecurity.api.util.npc.PacketNPC;
import net.democracycraft.homelandSecurity.internal.util.StyledLog;
import net.democracycraft.homelandSecurity.internal.util.database.repo.modules.PlayerSettingsModule;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The per-player corpse visibility rules, layered strongest first:
 * <ol>
 *   <li><b>Search focus</b>: while a detective runs a clue-search minigame, only that
 *       investigation's corpse exists for them - every other scene's body hides, wherever they
 *       stand, and comes back when the run ends (every ending funnels through the minigame's
 *       cleanup, admin cancel included).</li>
 *   <li><b>Performance mode</b>: scene corpses are only visible from inside their crime scene.
 *       On by default - rendering less is the right guess for a player who never chose - and
 *       opting out is what {@code /hs performance off} records. The preference lives in the
 *       {@code player_settings} row; the in-memory set here is only the runtime cache the hot
 *       paths read. Seeded and restored on join, persisted on toggle - a failed save still
 *       leaves the mode working for the session.</li>
 * </ol>
 */
public class PerformanceModeManager implements Listener {

    private final @NotNull HomelandSecurity plugin;
    private final @NotNull Set<UUID> enabled = ConcurrentHashMap.newKeySet();

    /** player -> the one investigation whose corpse they should see (clue-search focus). */
    private final @NotNull Map<UUID, UUID> corpseFocus = new ConcurrentHashMap<>();

    /** Lazily resolved: this manager is built before the database bootstrap exists. */
    private @Nullable PlayerSettingsModule settingsModule;

    public PerformanceModeManager(@NotNull HomelandSecurity plugin) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
    }

    public boolean isEnabled(@NotNull UUID playerUniqueIdentifier) {
        return enabled.contains(playerUniqueIdentifier);
    }

    /**
     * Turns the mode on or off, applies it to the world immediately - waiting for a chunk reload
     * would make the toggle look broken - and persists the choice. A running search focus is
     * untouched: the toggle records the preference, the focus keeps ruling until the run ends.
     *
     * @return true when the state actually changed
     */
    public boolean setEnabled(@NotNull Player player, boolean on) {
        boolean changed = on
                ? enabled.add(player.getUniqueId())
                : enabled.remove(player.getUniqueId());
        if (!changed) {
            return false;
        }

        refreshCorpseVisibility(player);
        persist(player.getUniqueId(), on);
        return true;
    }

    /**
     * Narrows the player's world to one case: from here every scene corpse but this
     * investigation's hides for them, whatever the performance mode says.
     */
    public void setCorpseFocus(@NotNull Player player, @NotNull UUID investigationUniqueIdentifier) {
        corpseFocus.put(player.getUniqueId(), Objects.requireNonNull(investigationUniqueIdentifier, "investigationUniqueIdentifier"));
        refreshCorpseVisibility(player);
    }

    /** Lifts the focus and puts the standing rules (performance mode or none) back in force. */
    public void clearCorpseFocus(@NotNull Player player) {
        if (corpseFocus.remove(player.getUniqueId()) != null && player.isOnline()) {
            refreshCorpseVisibility(player);
        }
    }

    /**
     * The one visibility rule, judged from where the player stands: focus first, then
     * performance mode, then visible.
     */
    public boolean shouldSeeCorpse(@NotNull Player player, @NotNull CrimeScene<?> scene) {
        UUID focus = corpseFocus.get(player.getUniqueId());
        if (focus != null) {
            return focus.equals(scene.getInvestigation().getUniqueIdentifier());
        }
        if (!isEnabled(player.getUniqueId())) {
            return true;
        }
        return isInside(player, scene);
    }

    /**
     * The exit variant: the player is leaving this scene, so standing inside no longer counts -
     * the exit trigger fires just inside the border, where {@link #shouldSeeCorpse} would still
     * say inside and leak the body on the way out.
     */
    public boolean shouldSeeCorpseLeaving(@NotNull Player player, @NotNull CrimeScene<?> scene) {
        UUID focus = corpseFocus.get(player.getUniqueId());
        if (focus != null) {
            return focus.equals(scene.getInvestigation().getUniqueIdentifier());
        }
        return !isEnabled(player.getUniqueId());
    }

    /**
     * Re-judges every same-world scene corpse for this player and sends or removes each
     * accordingly - the single sweep behind toggles, focus changes and the join restore.
     */
    private void refreshCorpseVisibility(@NotNull Player player) {
        for (CrimeScene<?> scene : scenes()) {
            EntityCorpse<?> corpse = sceneCorpse(scene);
            if (corpse == null) {
                continue;
            }

            Location corpseLocation = corpse.getLocation();
            if (corpseLocation.getWorld() == null || !player.getWorld().equals(corpseLocation.getWorld())) {
                continue; // invisible across worlds either way
            }

            if (shouldSeeCorpse(player, scene)) {
                if (player.isChunkSent(Chunk.getChunkKey(corpseLocation))) {
                    corpse.spawn(player);
                }
            } else {
                corpse.despawn(player); // peek-guarded: a body that never spawned stays absent
            }
        }
    }

    /**
     * Seeds the default and restores the persisted preference when a player joins.
     * <p>
     * LOWEST priority, so the seed lands before the corpse-display join handler reads it: the
     * mode defaults ON, and the default must already be in force while that handler decides what
     * to send. The row then confirms or corrects it - correcting an opted-out player means
     * re-showing a few corpses, the cheaper of the two possible wrong guesses.
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onPlayerJoin(@NotNull PlayerJoinEvent event) {
        Player player = event.getPlayer();
        enabled.add(player.getUniqueId());

        PlayerSettingsModule module = settingsModule();
        if (module == null) {
            return; // database not up: the default stands for the session
        }

        module.getOrCreateSettings(player.getUniqueId())
                .thenAccept(settings -> {
                    if (settings.isPerformanceMode()) {
                        return; // the seeded default was right
                    }
                    plugin.getServer().getScheduler().runTask(plugin, () -> {
                        if (player.isOnline() && enabled.remove(player.getUniqueId())) {
                            refreshCorpseVisibility(player);
                        }
                    });
                })
                .exceptionally(loadFailed -> {
                    StyledLog.warn(plugin.getComponentLogger(), "Settings",
                            "Failed to load the settings of " + player.getName() + ": " + loadFailed.getMessage());
                    return null;
                });
    }

    /** Only the caches: the row already holds the truth, and it reloads on the next join. */
    @EventHandler
    public void onPlayerQuit(@NotNull PlayerQuitEvent event) {
        enabled.remove(event.getPlayer().getUniqueId());
        corpseFocus.remove(event.getPlayer().getUniqueId());
    }

    private void persist(@NotNull UUID playerUniqueIdentifier, boolean on) {
        PlayerSettingsModule module = settingsModule();
        if (module == null) {
            return; // database not up: the toggle still works for this session
        }

        module.updatePerformanceMode(playerUniqueIdentifier, on)
                .exceptionally(saveFailed -> {
                    StyledLog.warn(plugin.getComponentLogger(), "Settings",
                            "Failed to persist the performance mode of " + playerUniqueIdentifier + ": " + saveFailed.getMessage());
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

    /**
     * Whether this NPC is a scene corpse the visibility rules currently hide from this player -
     * a search focus on another case, or performance mode outside the corpse's scene. NPCs that
     * are no scene's corpse - mannequins and the like - are never touched.
     */
    public boolean shouldHideCorpseFrom(@NotNull Player player, @NotNull PacketNPC npc) {
        if (!isEnabled(player.getUniqueId()) && !corpseFocus.containsKey(player.getUniqueId())) {
            return false;
        }

        for (CrimeScene<?> scene : scenes()) {
            EntityCorpse<?> corpse = sceneCorpse(scene);
            if (corpse == null || corpse.getSpawnedNPC() != npc) {
                continue;
            }
            return !shouldSeeCorpse(player, scene);
        }
        return false;
    }

    private static boolean isInside(@NotNull Player player, @NotNull CrimeScene<?> scene) {
        return player.getWorld().equals(scene.getCenterLocation().getWorld())
                && scene.getBoundingBox().contains(player.getLocation().toVector());
    }

    private static @Nullable EntityCorpse<?> sceneCorpse(@NotNull CrimeScene<?> scene) {
        if (scene.getInvestigation() instanceof MurderInvestigation murder
                && murder.getCorpse() instanceof EntityCorpse<?> corpse) {
            return corpse;
        }
        return null;
    }

    private @NotNull Collection<CrimeScene<?>> scenes() {
        try {
            return plugin.getCrimeSceneManager().getScenes();
        } catch (IllegalStateException notLoadedYet) {
            return List.of();
        }
    }
}
