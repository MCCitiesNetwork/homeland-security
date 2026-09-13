package net.democracycraft.homelandSecurity.api.data.damage;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public enum AttackType {
    PROJECTILE,
    /** A gun from a firearms plugin. A bullet is a projectile, but the clue it leaves is a casing, not an arrow. */
    FIREARM,
    MELEE, // weapon attack
    ANONYMOUS_MELEE,// anonymous attack
    ANONYMOUS_PROJECTILE;

    public static @Nullable AttackType valueOfIgnoreCase(@NotNull String name) {
        for (AttackType type : values()) {
            if (type.name().equalsIgnoreCase(name)) {
                return type;
            }
        }
        return null;
    }
}
