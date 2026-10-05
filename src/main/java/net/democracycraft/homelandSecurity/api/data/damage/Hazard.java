package net.democracycraft.homelandSecurity.api.data.damage;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

/**
 * Something in the world that hurts whoever ends up in it, and that a player can put somebody
 * into: a drop, lava, a cactus.
 * <p>
 * Not every way of being hurt without an attacker. Hunger, poison, the world border and
 * {@code /kill} are left out on purpose - nobody is knocked into those - so their damage reads as
 * no hazard at all and is never anybody's doing.
 */
public enum Hazard {
    FALL,
    VOID,
    LAVA,
    FIRE,
    CACTUS,
    BERRY_BUSH,
    SUFFOCATION,
    DROWNING,
    FREEZING,
    /** Flying into a wall on an elytra. */
    IMPACT,
    /** A stored hazard this version cannot read. Never recorded, only read back. */
    UNKNOWN;

    /**
     * The hazard behind a Minecraft damage type, or null when the damage is not a hazard.
     * <p>
     * Read off the damage type rather than the damage cause: landing an ender pearl reports its
     * cause as a fall, and throwing a pearl is not being knocked off a ledge.
     *
     * @param damageTypeKey the key of the damage type without its namespace, such as {@code lava}
     */
    public static @Nullable Hazard ofDamageType(@NotNull String damageTypeKey) {
        return switch (damageTypeKey.toLowerCase(Locale.ROOT)) {
            case "fall", "stalagmite" -> FALL;
            case "out_of_world" -> VOID;
            case "lava" -> LAVA;
            case "in_fire", "on_fire", "campfire", "hot_floor" -> FIRE;
            case "cactus" -> CACTUS;
            case "sweet_berry_bush" -> BERRY_BUSH;
            case "in_wall" -> SUFFOCATION;
            case "drown" -> DROWNING;
            case "freeze" -> FREEZING;
            case "fly_into_wall" -> IMPACT;
            default -> null;
        };
    }

    /** The hazard stored under this name, or {@link #UNKNOWN} for one this version does not know. */
    public static @NotNull Hazard ofStored(@Nullable String name) {
        if (name == null) {
            return UNKNOWN;
        }
        for (Hazard hazard : values()) {
            if (hazard.name().equalsIgnoreCase(name.trim())) {
                return hazard;
            }
        }
        return UNKNOWN;
    }
}
