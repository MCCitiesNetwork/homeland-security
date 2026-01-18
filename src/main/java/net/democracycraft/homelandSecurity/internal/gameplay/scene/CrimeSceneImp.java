package net.democracycraft.homelandSecurity.internal.gameplay.scene;

import net.democracycraft.homelandSecurity.api.HomelandSecurityApi;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.gameplay.scene.CrimeScene;
import net.democracycraft.homelandSecurity.internal.gameplay.scene.border.SceneBorder;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.util.BoundingBox;
import org.jetbrains.annotations.NotNull;
import org.jspecify.annotations.NonNull;

import java.util.Collection;

public abstract class CrimeSceneImp<InvestigationType extends Investigation<?,?>> implements CrimeScene<InvestigationType> {

    protected final InvestigationType investigation;

    protected final SceneBorder sceneBorder;

    protected final Location centerLocation;

    protected final HomelandSecurityApi api;

    protected CrimeSceneImp(@NotNull InvestigationType investigation, @NotNull HomelandSecurityApi api) {
        this.investigation = investigation;
        centerLocation = investigation.getCrimeLocation();

        this.api = api;
        this.sceneBorder = new SceneBorder(BoundingBox.of(centerLocation, 25,25,25), api);
    }

    @Override
    public @NotNull BoundingBox getBoundingBox() {
        return sceneBorder.getBoundingBox() ; // TODO make configurable range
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

}
