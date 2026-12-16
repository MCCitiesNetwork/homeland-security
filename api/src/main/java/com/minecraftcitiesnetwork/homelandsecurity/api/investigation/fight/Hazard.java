package com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight;

import org.jetbrains.annotations.NotNull;

import java.util.Locale;
import java.util.Optional;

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
    /** Withering somebody applied. Never a hazard somebody is knocked into: see {@code LastingHarm}. */
    WITHER,
    /** Poison somebody applied. Never a hazard somebody is knocked into: see {@code LastingHarm}. */
    POISON,
    /** A stored hazard this version cannot read. Never recorded, only read back. */
    UNKNOWN;

    /**
     * The hazard behind a Minecraft damage type, or empty when the damage is not a hazard.
     * <p>
     * Read off the damage type rather than the damage cause: landing an ender pearl reports its
     * cause as a fall, and throwing a pearl is not being knocked off a ledge.
     *
     * @param damageTypeKey the key of the damage type without its namespace, such as {@code lava}
     */
    public static @NotNull Optional<Hazard> ofDamageType(@NotNull String damageTypeKey) {
        return switch (damageTypeKey.toLowerCase(Locale.ROOT)) {
            case "fall", "stalagmite" -> Optional.of(FALL);
            case "out_of_world" -> Optional.of(VOID);
            case "lava" -> Optional.of(LAVA);
            case "in_fire", "on_fire", "campfire", "hot_floor" -> Optional.of(FIRE);
            case "cactus" -> Optional.of(CACTUS);
            case "sweet_berry_bush" -> Optional.of(BERRY_BUSH);
            case "in_wall" -> Optional.of(SUFFOCATION);
            case "drown" -> Optional.of(DROWNING);
            case "freeze" -> Optional.of(FREEZING);
            case "fly_into_wall" -> Optional.of(IMPACT);
            default -> Optional.empty();
        };
    }

    /** The hazard stored under this name, or {@link #UNKNOWN} for one this version does not know. */
    public static @NotNull Hazard ofStored(@NotNull String name) {
        for (Hazard hazard : values()) {
            if (hazard.name().equalsIgnoreCase(name.trim())) {
                return hazard;
            }
        }
        return UNKNOWN;
    }
}
