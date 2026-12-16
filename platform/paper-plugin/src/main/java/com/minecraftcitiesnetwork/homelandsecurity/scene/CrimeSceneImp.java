package com.minecraftcitiesnetwork.homelandsecurity.scene;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.Investigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.scene.CrimeScene;
import com.minecraftcitiesnetwork.homelandsecurity.scene.border.SceneBorder;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.util.BoundingBox;
import org.jetbrains.annotations.NotNull;

import java.lang.ref.Reference;
import java.lang.ref.WeakReference;
import java.util.Collection;
import java.util.Optional;

public abstract class CrimeSceneImp<InvestigationType extends Investigation<?,?>, CrimeSceneConfigType extends CrimeSceneConfig>
        implements CrimeScene<InvestigationType> {

    protected final @NotNull InvestigationType investigation;

    protected final @NotNull SceneBorder sceneBorder;

    protected final @NotNull Location centerLocation;

    /** The centre's world, held weakly as the centre holds it, so an unloaded world is let go. */
    private final @NotNull Reference<World> world;

    protected final @NotNull SceneHost api;

    protected final @NotNull CrimeSceneConfigType config;

    protected CrimeSceneImp(@NotNull InvestigationType investigation, @NotNull SceneHost api, @NotNull CrimeSceneConfigType config) {
        this.investigation = investigation;
        centerLocation = investigation.crimeLocation();
        this.world = new WeakReference<>(centerLocation.getWorld());
        this.config = config;
        this.api = api;
        int sceneSize = config.sceneSize();
        this.sceneBorder = new SceneBorder(BoundingBox.of(centerLocation, sceneSize, sceneSize, sceneSize), api::packetEventsAPI);
    }

    @Override
    public @NotNull BoundingBox boundingBox() {
        return sceneBorder.boundingBox();
    }

    @Override
    public @NotNull InvestigationType investigation() {
        return investigation;
    }

    @Override
    public void showBorders(@NotNull Player player) {
        sceneBorder.showToPlayer(player);
    }

    @Override
    public void hideBorders(@NotNull Player player) {
        sceneBorder.hideFromPlayer(player);
    }

    @Override
    public @NotNull Location centerLocation(){
        return centerLocation.clone();
    }

    @Override
    public @NotNull Optional<World> world() {
        return Optional.ofNullable(world.get());
    }

    @Override
    public @NotNull Collection<Player> playersInScene() {
        return centerLocation.getWorld().getNearbyEntities(boundingBox(),
                        entity -> entity instanceof Player)
                .stream()
                .map(entity -> (Player) entity)
                .toList();
    }

    @Override
    public boolean isInScene(@NotNull Player player){
        return playersInScene().contains(player);
    }

    /**
     * Ends this player's Directions guidance when, and only when, it points into this scene.
     * <p>
     * Scoped by destination on purpose: a player merely crossing this scene while guided somewhere
     * else - a processing room, another case - keeps their guidance.
     * <p>
     * Called from both ends of a guidance's life: arriving, where reaching the scene is the whole
     * point, and teardown, where the scene the arrow points at is about to stop existing. A case
     * that closes under a detective still walking to it would otherwise leave them steered at a
     * despawned body.
     *
     * @param player the guided player
     */
    public void stopGuidanceInto(@NotNull Player player) {
        try {
            var directionService = api.directionService();
            boolean guidedHere = directionService.getGuidanceDestination(player)
                    .filter(destination -> destination.getWorld() != null
                            && destination.getWorld().equals(centerLocation().getWorld())
                            && boundingBox().contains(destination.toVector()))
                    .isPresent();
            if (guidedHere) {
                directionService.stopGuidance(player);
            }
        } catch (IllegalStateException notReady) {
            // Direction service not initialized yet; nothing can have been guiding this early.
        }
    }

}
