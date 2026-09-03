package net.democracycraft.homelandSecurity.internal.gameplay.scene;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.gameplay.scene.CrimeScene;
import net.democracycraft.homelandSecurity.internal.data.config.game.scene.CrimeSceneConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.scene.border.SceneBorder;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.util.BoundingBox;
import org.jetbrains.annotations.NotNull;
import org.jspecify.annotations.NonNull;

import java.util.Collection;

public abstract class CrimeSceneImp<InvestigationType extends Investigation<?,?>, CrimeSceneConfigType extends CrimeSceneConfig> implements CrimeScene<InvestigationType> {

    protected final InvestigationType investigation;

    protected final SceneBorder sceneBorder;

    protected final Location centerLocation;

    protected final HomelandSecurity api;

    protected final CrimeSceneConfigType config;

    protected CrimeSceneImp(@NotNull InvestigationType investigation, @NotNull HomelandSecurity api, @NotNull CrimeSceneConfigType config) {
        this.investigation = investigation;
        centerLocation = investigation.getCrimeLocation();
        this.config = config;
        this.api = api;
        int sceneSize = config.getSceneSize();
        this.sceneBorder = new SceneBorder(BoundingBox.of(centerLocation, sceneSize, sceneSize, sceneSize), api);
    }

    @Override
    public @NotNull BoundingBox getBoundingBox() {
        return sceneBorder.getBoundingBox();
    }

    @Override
    public @NotNull InvestigationType getInvestigation() {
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
    public @NonNull Location getCenterLocation(){
        return centerLocation.clone();
    }

    @Override
    public @NotNull Collection<Player> getPlayersInScene() {
        return centerLocation.getWorld().getNearbyEntities(getBoundingBox(),
                        entity -> entity instanceof Player)
                .stream()
                .map(entity -> (Player) entity)
                .toList();
    }

    @Override
    public boolean isInScene(@NotNull Player player){
        return getPlayersInScene().contains(player);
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
            var directionService = api.getDirectionService();
            Location guidanceDestination = directionService.getGuidanceDestination(player);
            if (guidanceDestination != null
                    && guidanceDestination.getWorld() != null
                    && guidanceDestination.getWorld().equals(getCenterLocation().getWorld())
                    && getBoundingBox().contains(guidanceDestination.toVector())) {
                directionService.stopGuidance(player);
            }
        } catch (IllegalStateException notReady) {
            // Direction service not initialized yet; nothing can have been guiding this early.
        }
    }

}
