package net.democracycraft.homelandSecurity.api.gameplay.scene;

import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.brushable.BrushableAdapter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;

public interface MurderCrimeScene extends CrimeScene<MurderInvestigation>{

    void activateBrushables();

    void deactivateBrushables();

    /**
     * Tears the brushable layer down for good: unregisters every adapter from the packet manager
     * and removes its item display, whether the clues were ever activated for a search.
     * <p>
     * Use when the scene itself goes away (case closed, plugin disable).
     * {@link #deactivateBrushables()} is the softer counterpart, which only undoes an activation.
     */
    void disposeBrushables();

    void sendBrushablePackets(@NotNull Player player);

    @NotNull List<BrushableAdapter> getBrushableAdapters();

    boolean isBrushable(@NotNull BrushableAdapter brushableAdapter);

}
