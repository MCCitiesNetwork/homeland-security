package net.democracycraft.homelandSecurity.internal.gameplay.scene;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.HomelandSecurityApi;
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

}
