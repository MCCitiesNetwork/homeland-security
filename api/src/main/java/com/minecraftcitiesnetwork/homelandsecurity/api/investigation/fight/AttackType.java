package com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight;

import org.jetbrains.annotations.NotNull;

import java.util.Optional;

public enum AttackType {
    PROJECTILE,
    /** A gun from a firearms plugin. A bullet is a projectile, but the clue it leaves is a casing, not an arrow. */
    FIREARM,
    /** An explosion somebody lit. It has no weapon to leave behind, so the clue is what the blast left. */
    EXPLOSIVE,
    /** A blow with an empty hand. It leaves no weapon, so the clue is what the beating left. */
    UNARMED,
    /** A pet's attack. Its clue is what the animal left, and it belongs to the owner. */
    BITE,
    MELEE, // weapon attack
    ANONYMOUS_MELEE,// anonymous attack
    ANONYMOUS_PROJECTILE;

    /** The attack type of this name, ignoring case, or empty when there is none. */
    public static @NotNull Optional<AttackType> valueOfIgnoreCase(@NotNull String name) {
        for (AttackType type : values()) {
            if (type.name().equalsIgnoreCase(name)) {
                return Optional.of(type);
            }
        }
        return Optional.empty();
    }
}
