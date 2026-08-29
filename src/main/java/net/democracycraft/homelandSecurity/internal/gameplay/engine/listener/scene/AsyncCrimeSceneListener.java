package net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.scene;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.scene.CrimeScene;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.movement.AbstractMovementListener;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

public class AsyncCrimeSceneListener extends AbstractMovementListener {

    private final HomelandSecurity api;

    public AsyncCrimeSceneListener(HomelandSecurity api) {
        this.api = api;
    }

    @Override
    protected void handleMovement(
            @NotNull UUID uid,
            @NotNull UUID worldId,
            @Nullable Vector oldPosition,
            @NotNull Vector newPosition
    ) {

        if (!api.isInvestigationManagerReady()) {
            return;
        }

        for (CrimeScene<?> crimeScene : api.getCrimeSceneManager().getScenes()) {

            // Scenes of other worlds are not comparable by coordinates.
            if (!isSceneInWorld(crimeScene, worldId)) {
                continue;
            }

            BoundingBox region = crimeScene.getBoundingBox();

            BoundingBox triggerZone = region.clone().expand(-1.2, 0, -1.2);

            boolean isNowInside = triggerZone.contains(
                    newPosition.getX(),
                    newPosition.getY(),
                    newPosition.getZ()
            );

            boolean wasInside = (oldPosition != null) && triggerZone.contains(
                    oldPosition.getX(),
                    oldPosition.getY(),
                    oldPosition.getZ()
            );

            if (isNowInside == wasInside) {
                continue;
            }

            dispatchTransition(uid, crimeScene, isNowInside);
        }
    }

    @Override
    protected void handleWorldChange(
            @NotNull UUID uid,
            @NotNull UUID oldWorldId,
            @NotNull Vector lastPositionInOldWorld
    ) {
        if (!api.isInvestigationManagerReady()) {
            return;
        }

        // Leaving a world exits every scene the player occupied there; entries in the new world
        // fire from the regular movement path (old position reads as null there).
        for (CrimeScene<?> crimeScene : api.getCrimeSceneManager().getScenes()) {
            if (!isSceneInWorld(crimeScene, oldWorldId)) {
                continue;
            }

            BoundingBox triggerZone = crimeScene.getBoundingBox().clone().expand(-1.2, 0, -1.2);
            if (triggerZone.contains(
                    lastPositionInOldWorld.getX(),
                    lastPositionInOldWorld.getY(),
                    lastPositionInOldWorld.getZ())) {
                dispatchTransition(uid, crimeScene, false);
            }
        }
    }

    private static boolean isSceneInWorld(@NotNull CrimeScene<?> crimeScene, @NotNull UUID worldId) {
        World sceneWorld = crimeScene.getCenterLocation().getWorld();
        return sceneWorld != null && sceneWorld.getUID().equals(worldId);
    }

    private void dispatchTransition(@NotNull UUID uid, @NotNull CrimeScene<?> crimeScene, boolean entered) {
        new BukkitRunnable() {
            @Override
            public void run() {
                var player = api.getServer().getPlayer(uid);
                if (player == null || !player.isOnline()) return;

                if (entered) {
                    // Entry still requires the player to actually be in the scene's world by the
                    // time this runs (they may have teleported again mid-flight); exits are always
                    // safe to process.
                    if (!player.getWorld().equals(crimeScene.getCenterLocation().getWorld())) {
                        return;
                    }
                    crimeScene.managePlayerEntry(player);
                    awardDetectiveVisit(crimeScene, player);
                } else {
                    crimeScene.managePlayerExit(player);
                }
            }
        }.runTask(api);
    }

    /**
     * Awards the crime scene visit progress when the entering player is a detective on the
     * scene's investigation. The once-per-detective guard lives in the access helper.
     */
    private void awardDetectiveVisit(@NotNull CrimeScene<?> crimeScene, @NotNull Player player) {
        try {
            var investigation = crimeScene.getInvestigation();
            if (investigation.isDetective(player.getUniqueId())) {
                api.getInvestigationAccessHelper().awardVisitCrimeScene(player, investigation);
            }
        } catch (IllegalStateException notReady) {
            // Access helper not initialized yet; the visit simply does not award this early.
        }
    }
}
