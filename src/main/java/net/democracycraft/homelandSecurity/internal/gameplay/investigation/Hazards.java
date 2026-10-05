package net.democracycraft.homelandSecurity.internal.gameplay.investigation;

import net.democracycraft.homelandSecurity.api.data.damage.Hazard;
import org.bukkit.damage.DamageSource;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Reads the hazard off a damage source, the same way for the damage and for the death: the
 * recorder asks while they are being hurt, the death listener asks when it has killed them, and
 * the two must name the same thing.
 */
public final class Hazards {

    private Hazards() {
    }

    /** The hazard that dealt this damage, or null when it was not one. */
    public static @Nullable Hazard of(@NotNull DamageSource source) {
        return Hazard.ofDamageType(source.getDamageType().getKey().getKey());
    }
}
