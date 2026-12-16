package com.minecraftcitiesnetwork.homelandsecurity.investigation.hazard;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.Hazard;
import org.bukkit.damage.DamageSource;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;

/**
 * Reads the hazard off a damage source, the same way for the damage and for the death: the
 * recorder asks while they are being hurt, the death listener asks when it has killed them, and
 * the two must name the same thing.
 */
public final class Hazards {

    private Hazards() {
    }

    /** The hazard that dealt this damage, or empty when it was not one. */
    public static @NotNull Optional<Hazard> of(@NotNull DamageSource source) {
        return Hazard.ofDamageType(source.getDamageType().getKey().getKey());
    }

    /** The lasting harm that dealt this damage - a burn, withering, poison - or empty when it was none. */
    public static @NotNull Optional<LastingHarm.Kind> lasting(@NotNull DamageSource source) {
        return LastingHarm.Kind.ofDamageType(source.getDamageType().getKey().getKey());
    }
}
