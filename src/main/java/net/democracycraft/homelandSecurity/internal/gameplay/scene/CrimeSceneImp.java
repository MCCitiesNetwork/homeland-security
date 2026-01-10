package net.democracycraft.homelandSecurity.internal.gameplay.scene;

import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerInitializeWorldBorder;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.gameplay.scene.CrimeScene;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.util.BoundingBox;
import org.jetbrains.annotations.NotNull;

public abstract class CrimeSceneImp<InvestigationType extends Investigation<?,?>> implements CrimeScene<InvestigationType> {

    private final InvestigationType investigation;

    private final Location centerLocation;

    protected CrimeSceneImp(@NotNull InvestigationType investigation) {
        this.investigation = investigation;
        centerLocation = investigation.getCrimeLocation();
    }

    @Override
    public @NotNull BoundingBox getBoundingBox() {
        return BoundingBox.of(centerLocation, 25,25,25); // TODO make configurable range
    }

    @Override
    public @NotNull InvestigationType getInvestigation() {
        return null;
    }

    @Override
    public void showBorders(Player player) {
    }
}
