package net.democracycraft.homelandSecurity.api.gameplay.scene;

import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import org.bukkit.entity.Player;
import org.bukkit.util.BoundingBox;
import org.jetbrains.annotations.NotNull;

public interface CrimeScene<InvestigationType extends Investigation<?,?>> {

    @NotNull BoundingBox getBoundingBox();

    @NotNull InvestigationType getInvestigation();

    void showBorders(Player player);

    void hideBorders(Player player);

    void showCluesDisplay(Player player);

    void hideCluesDisplay(Player player);
}
