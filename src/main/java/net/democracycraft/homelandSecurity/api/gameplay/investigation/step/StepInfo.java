package net.democracycraft.homelandSecurity.api.gameplay.investigation.step;

import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;

import java.util.Map;

/**
 * What matters about a step right now, for the detective looking at it.
 * <p>
 * Every step renders through the same configurable screens - one step menu, one action bar - so a
 * step does not draw anything itself. What makes the visit-scene step show the scene's coordinates
 * and the analyze step point at the nearest scanner is this object: each step type distils its own
 * important data into placeholders, and the YAML templates decide how they read.
 *
 * @see InvestigationStep#getStepInfo
 */
public interface StepInfo {

    /**
     * The placeholders this step resolves, merged over the investigation's own when rendering.
     *
     * @return the placeholder map, e.g. {@code %location%}, {@code %distance%}
     */
    @NotNull Map<String, String> placeholders();

    @Contract("_ -> new")
    static @NotNull StepInfo of(@NotNull Map<String, String> placeholders) {
        Map<String, String> copy = Map.copyOf(placeholders);
        return () -> copy;
    }
}
