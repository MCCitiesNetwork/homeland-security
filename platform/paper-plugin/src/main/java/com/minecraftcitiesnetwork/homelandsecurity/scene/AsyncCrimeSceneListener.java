package com.minecraftcitiesnetwork.homelandsecurity.scene;

import org.bukkit.plugin.Plugin;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.progress.InvestigationAccessHelper;
import java.util.function.Supplier;
import com.minecraftcitiesnetwork.homelandsecurity.api.scene.CrimeSceneManager;
import java.util.function.BooleanSupplier;
import com.minecraftcitiesnetwork.homelandsecurity.api.scene.CrimeScene;
import com.minecraftcitiesnetwork.homelandsecurity.region.AbstractMovementListener;
import com.minecraftcitiesnetwork.homelandsecurity.region.ServerAgreedTransitions;
import com.minecraftcitiesnetwork.homelandsecurity.util.Positions;
import org.bukkit.entity.Player;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;
import java.util.function.Predicate;
import java.util.logging.Logger;

public final class AsyncCrimeSceneListener extends AbstractMovementListener {

    /** How far inside a scene's sides a crossing is judged, so the border is in view by then. */
    private static final double TRIGGER_MARGIN = 1.2;

    private final @NotNull BooleanSupplier isInvestigationManagerReady;
    private final @NotNull Supplier<CrimeSceneManager> crimeSceneManager;
    private final @NotNull Supplier<InvestigationAccessHelper> investigationAccessHelper;
    /**
     * Each crossing is acted on once the server's own position agrees. Entering shows the body by
     * where the server has the player, and the trigger's margin covers a step behind only from the
     * side: from above or below, the body was judged from outside and not shown.
     */
    private final @NotNull ServerAgreedTransitions<CrimeScene<?>> transitions;

    public AsyncCrimeSceneListener(@NotNull Plugin api, @NotNull Logger logger, @NotNull BooleanSupplier isInvestigationManagerReady,
            @NotNull Supplier<CrimeSceneManager> crimeSceneManager, @NotNull Supplier<InvestigationAccessHelper> investigationAccessHelper) {
        this.isInvestigationManagerReady = isInvestigationManagerReady;
        this.crimeSceneManager = crimeSceneManager;
        this.investigationAccessHelper = investigationAccessHelper;
        this.transitions = new ServerAgreedTransitions<>(api, logger, this::trackServerPosition,
                // By the case's id and not the scene: kept for the player's whole session, the scene
                // itself would hold every torn-down scene they ever crossed, body and all.
                scene -> scene.investigation().uniqueIdentifier(),
                (player, scene) -> isSceneInWorld(scene, player.getWorld().getUID())
                        && inTriggerZone(scene, Positions.of(player).toVector()),
                this::crossed);
    }

    @Override
    protected void handleMovement(
            @NotNull UUID uid,
            @NotNull UUID worldId,
            @NotNull Vector oldPosition,
            @NotNull Vector newPosition
    ) {
        transitions(uid, worldId, newPosition, scene -> inTriggerZone(scene, oldPosition));
    }

    @Override
    protected void handleFirstPosition(@NotNull UUID uid, @NotNull UUID worldId, @NotNull Vector newPosition) {
        transitions(uid, worldId, newPosition, _ -> false);
    }

    private void transitions(
            @NotNull UUID uid,
            @NotNull UUID worldId,
            @NotNull Vector newPosition,
            @NotNull Predicate<CrimeScene<?>> wasInsideBefore
    ) {
        if (!isInvestigationManagerReady.getAsBoolean()) {
            return;
        }

        // Every scene on every move packet, so the coordinates come first and copy nothing. Only a
        // crossing asks the world: scenes of other worlds are not comparable by coordinates.
        for (CrimeScene<?> crimeScene : crimeSceneManager.get().scenes()) {
            boolean isNowInside = inTriggerZone(crimeScene, newPosition);
            if (isNowInside != wasInsideBefore.test(crimeScene) && isSceneInWorld(crimeScene, worldId)) {
                transitions.seen(uid, crimeScene, isNowInside);
            }
        }
    }

    @Override
    protected void handleWorldChange(
            @NotNull UUID uid,
            @NotNull UUID oldWorldId,
            @NotNull Vector lastPositionInOldWorld
    ) {
        // Leaving a world exits every scene the player occupied there; entries in the new world
        // fire from the regular movement path (old position reads as null there).
        if (isInvestigationManagerReady.getAsBoolean()) {
            for (CrimeScene<?> crimeScene : crimeSceneManager.get().scenes()) {
                if (isSceneInWorld(crimeScene, oldWorldId) && inTriggerZone(crimeScene, lastPositionInOldWorld)) {
                    transitions.seen(uid, crimeScene, false);
                }
            }
        }
        // After the exits, so an exit already acted on is not acted on again.
        transitions.startedAfresh(uid);
    }

    @Override
    protected void handleDisconnect(@NotNull UUID uid) {
        transitions.left(uid);
    }

    /**
     * Whether a position is where a crossing of the scene is judged: inside it, and at least
     * {@link #TRIGGER_MARGIN} inside its sides. Read off the scene's own box, which is not to be
     * changed, without a copy. Half-open as {@link BoundingBox#contains(Vector)} is.
     */
    private static boolean inTriggerZone(@NotNull CrimeScene<?> crimeScene, @NotNull Vector position) {
        BoundingBox box = crimeScene.boundingBox();
        return position.getX() >= box.getMinX() + TRIGGER_MARGIN && position.getX() < box.getMaxX() - TRIGGER_MARGIN
                && position.getY() >= box.getMinY() && position.getY() < box.getMaxY()
                && position.getZ() >= box.getMinZ() + TRIGGER_MARGIN && position.getZ() < box.getMaxZ() - TRIGGER_MARGIN;
    }

    /** Whether the scene is in the given world. A scene whose world has gone is in none. */
    private static boolean isSceneInWorld(@NotNull CrimeScene<?> crimeScene, @NotNull UUID worldId) {
        return crimeScene.world().filter(world -> world.getUID().equals(worldId)).isPresent();
    }

    private void crossed(@NotNull Player player, @NotNull CrimeScene<?> crimeScene, boolean entered) {
        // A scene torn down while the crossing waited is not entered again: that would show its body.
        // Its exit still runs: the teardown hides the scene only from those inside its box, and a
        // player whose exit waited may have walked past it by then.
        if (entered && crimeSceneManager.get().getSceneByInvestigationId(crimeScene.investigation().uniqueIdentifier())
                .filter(crimeScene::equals).isEmpty()) {
            return;
        }
        if (entered) {
            crimeScene.managePlayerEntry(player);
            awardDetectiveVisit(crimeScene, player);
        } else {
            crimeScene.managePlayerExit(player);
        }
    }

    /**
     * Awards the crime scene visit progress when the entering player is a detective on the
     * scene's investigation. The once-per-detective guard lives in the access helper.
     */
    private void awardDetectiveVisit(@NotNull CrimeScene<?> crimeScene, @NotNull Player player) {
        try {
            var investigation = crimeScene.investigation();
            if (investigation.isDetective(player.getUniqueId())) {
                investigationAccessHelper.get().awardVisitCrimeScene(player, investigation);
            }
        } catch (IllegalStateException notReady) {
            // Access helper not initialized yet; the visit simply does not award this early.
        }
    }
}
