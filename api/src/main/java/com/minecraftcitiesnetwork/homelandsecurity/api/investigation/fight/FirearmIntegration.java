package com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight;

import org.jetbrains.annotations.NotNull;

/**
 * The firearms plugin this server's guns come from, if any.
 * <p>
 * Guns are not part of the game; they come from a plugin whose bullets are not entities, so
 * without listening to it a shooting is recorded as a melee hit with whatever was in hand and a
 * missed shot is not recorded at all. The available implementation listens; the unavailable one
 * does nothing, and everything else records exactly as it did before there were guns.
 *
 * <h2>Nothing depends on it</h2>
 * A gun hit still reaches the case through the same damage event as a punch. What the integration
 * adds is the truth about the item, the distance and the direction, and the misses.
 */
public interface FirearmIntegration {

    /** The plugin's name for a boot line or a status screen, or a plain 'none'. */
    @NotNull String pluginName();

    /** Shots fired and not yet ended, for the counters command; zero without a firearms plugin. */
    int shotsInFlight();
}
