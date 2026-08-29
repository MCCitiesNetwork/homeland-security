package net.democracycraft.homelandSecurity.api.gameplay.investigation.step;

import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;

/**
 * A step that guides the detective somewhere.
 * <p>
 * The target is asked for fresh on every read, and it takes the detective as an argument, so a step
 * whose destination depends on where the detective stands can move it: the analyze-evidence step
 * returns the scanner <em>nearest to them right now</em>, which is what makes the action bar switch
 * guidance to a closer scanner as they walk.
 *
 * @param <InvestigationType> the kind of investigation this step belongs to
 */
public interface LocationStep<InvestigationType extends Investigation<?, ?>> extends InvestigationStep<InvestigationType> {

    /**
     * Where this step is currently sending the detective.
     *
     * @param detective     the detective being guided
     * @param investigation the investigation the step belongs to
     * @return the target, or empty when there is nowhere to point at (no scanner placed, world
     *         unloaded)
     */
    @NotNull Optional<Location> getTargetLocation(@NotNull Player detective, @NotNull InvestigationType investigation);
}
