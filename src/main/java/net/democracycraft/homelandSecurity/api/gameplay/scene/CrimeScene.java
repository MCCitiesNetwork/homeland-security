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

    void showBorders(Player player);

    void hideBorders(Player player);

    void showCluesDisplay(Player player);

    void showCluesHints(Player player);

    void hideCluesDisplay(Player player);

    void managePlayerEntry(Player player);

    void managePlayerExit(Player player);

    @NotNull Collection<Player> getPlayersInScene();


}
