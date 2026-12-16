package com.minecraftcitiesnetwork.homelandsecurity.settings;

import java.util.logging.Logger;
import org.bukkit.plugin.Plugin;
import com.minecraftcitiesnetwork.homelandsecurity.api.scene.CrimeSceneManager;
import java.util.function.Supplier;
import com.minecraftcitiesnetwork.homelandsecurity.database.HomelandDatabase;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.corpse.EntityCorpse;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.MurderInvestigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.scene.CrimeScene;
import com.minecraftcitiesnetwork.homelandsecurity.api.npc.NPC;
import com.minecraftcitiesnetwork.homelandsecurity.util.Positions;
import com.minecraftcitiesnetwork.homelandsecurity.util.StyledLog;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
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
 *       {@code PlayerSettings} row; the in-memory set here is only the runtime cache the hot
 *       paths read. Seeded and restored on join, persisted on toggle - a failed save still
 *       leaves the mode working for the session.</li>
 * </ol>
 */
public final class PerformanceModeManager {

    private final @NotNull Plugin plugin;
    private final @NotNull Logger logger;
    private final @NotNull Supplier<HomelandDatabase> homelandDatabase;
    private final @NotNull Supplier<CrimeSceneManager> crimeSceneManager;
    private final @NotNull Set<UUID> enabled = ConcurrentHashMap.newKeySet();

    /** player -> the one investigation whose corpse they should see (clue-search focus). */
    private final @NotNull Map<UUID, UUID> corpseFocus = new ConcurrentHashMap<>();

    /** Lazily resolved: this manager is built before the database bootstrap exists. */
    private @Nullable PlayerSettingsModule settingsModule;

    public PerformanceModeManager(@NotNull Plugin plugin, @NotNull Logger logger, @NotNull Supplier<HomelandDatabase> homelandDatabase,
            @NotNull Supplier<CrimeSceneManager> crimeSceneManager) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.logger = logger;
        this.homelandDatabase = homelandDatabase;
        this.crimeSceneManager = crimeSceneManager;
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
            return focus.equals(scene.investigation().uniqueIdentifier());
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
            return focus.equals(scene.investigation().uniqueIdentifier());
        }
        return !isEnabled(player.getUniqueId());
    }

    /**
     * Re-judges every same-world scene corpse for this player and sends or removes each
     * accordingly - the single sweep behind toggles, focus changes and the join restore.
     */
    private void refreshCorpseVisibility(@NotNull Player player) {
        for (CrimeScene<?> scene : scenes()) {
            sceneCorpse(scene).ifPresent(corpse -> refreshCorpseVisibility(player, scene, corpse));
        }
    }

    private void refreshCorpseVisibility(@NotNull Player player, @NotNull CrimeScene<?> scene, @NotNull EntityCorpse<?> corpse) {
        Location corpseLocation = corpse.location();
        if (corpseLocation.getWorld() == null || !player.getWorld().equals(corpseLocation.getWorld())) {
            return; // invisible across worlds either way
        }

        if (shouldSeeCorpse(player, scene)) {
            if (player.isChunkSent(Chunk.getChunkKey(corpseLocation))) {
                corpse.spawn(player);
            }
        } else {
            corpse.despawn(player); // peek-guarded: a body that never spawned stays absent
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
    void playerJoined(@NotNull Player player) {
        enabled.add(player.getUniqueId());

        // Database not up: the default stands for the session.
        settingsModule().ifPresent(module -> module.getOrCreateSettings(player.getUniqueId())
                .thenAccept(settings -> {
                    if (settings.performanceMode()) {
                        return; // the seeded default was right
                    }
                    plugin.getServer().getScheduler().runTask(plugin, () -> {
                        if (player.isOnline() && enabled.remove(player.getUniqueId())) {
                            refreshCorpseVisibility(player);
                        }
                    });
                })
                .exceptionally(loadFailed -> {
                    StyledLog.warn(logger, "Settings", "Failed to load the settings of " + player.getName(), loadFailed);
                    return null;
                }));
    }

    /** Only the caches: the row already holds the truth, and it reloads on the next join. */
    void playerQuit(@NotNull UUID player) {
        enabled.remove(player);
        corpseFocus.remove(player);
    }

    private void persist(@NotNull UUID playerUniqueIdentifier, boolean on) {
        // Database not up: the toggle still works for this session.
        settingsModule().ifPresent(module -> module.updatePerformanceMode(playerUniqueIdentifier, on)
                .exceptionally(saveFailed -> {
                    StyledLog.warn(logger, "Settings", "Failed to persist the performance mode of " + playerUniqueIdentifier, saveFailed);
                    return null;
                }));
    }

    private @NotNull Optional<PlayerSettingsModule> settingsModule() {
        if (settingsModule != null) {
            return Optional.of(settingsModule);
        }
        try {
            settingsModule = new PlayerSettingsModule(homelandDatabase.get());
            return Optional.of(settingsModule);
        } catch (IllegalStateException databaseNotUpYet) {
            return Optional.empty();
        }
    }

    /**
     * Whether this NPC is a scene corpse the visibility rules currently hide from this player -
     * a search focus on another case, or performance mode outside the corpse's scene. NPCs that
     * are no scene's corpse - mannequins and the like - are never touched.
     */
    public boolean shouldHideCorpseFrom(@NotNull Player player, @NotNull NPC npc) {
        if (!isEnabled(player.getUniqueId()) && !corpseFocus.containsKey(player.getUniqueId())) {
            return false;
        }

        for (CrimeScene<?> scene : scenes()) {
            // Plain checks and no Optional: this runs for every scene whenever the mode is on.
            if (scene.investigation() instanceof MurderInvestigation murder
                    && murder.corpse() instanceof EntityCorpse<?> corpse
                    && corpse.isSpawnedAs(npc)) {
                return !shouldSeeCorpse(player, scene);
            }
        }
        return false;
    }

    private static boolean isInside(@NotNull Player player, @NotNull CrimeScene<?> scene) {
        return player.getWorld().equals(scene.centerLocation().getWorld())
                && scene.boundingBox().contains(Positions.of(player).toVector());
    }

    private static @NotNull Optional<EntityCorpse<?>> sceneCorpse(@NotNull CrimeScene<?> scene) {
        if (scene.investigation() instanceof MurderInvestigation murder
                && murder.corpse() instanceof EntityCorpse<?> corpse) {
            return Optional.of(corpse);
        }
        return Optional.empty();
    }

    private @NotNull Collection<CrimeScene<?>> scenes() {
        try {
            return crimeSceneManager.get().scenes();
        } catch (IllegalStateException notLoadedYet) {
            return List.of();
        }
    }
}
