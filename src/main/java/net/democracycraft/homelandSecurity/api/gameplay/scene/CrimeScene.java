package net.democracycraft.homelandSecurity.api.gameplay.scene;

import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.util.BoundingBox;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;

public interface CrimeScene<InvestigationType extends Investigation<?,?>> {

    @NotNull BoundingBox getBoundingBox();

    @NotNull InvestigationType getInvestigation();

    @NotNull Location getCenterLocation();

    void showBorders(@NotNull Player player);

    void hideBorders(@NotNull Player player);

    void showCluesDisplay(@NotNull Player player);

    void showCluesHints(@NotNull Player player);

    void hideCluesDisplay(@NotNull Player player);

    void managePlayerEntry(@NotNull Player player);

    void managePlayerExit(@NotNull Player player);

    @NotNull Collection<Player> getPlayersInScene();

    boolean isInScene(@NotNull Player player);

}
