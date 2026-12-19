package com.minecraftcitiesnetwork.homelandsecurity.investigation.intent;

import org.jetbrains.annotations.NotNull;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Everything one player fired at one moment: the pellets of a shotgun blast, the arrows of a multishot
 * crossbow, or a single round. It was aimed at one place, so when any of it hits somebody, the rest
 * was not a miss at whoever else it went past.
 * <p>
 * Changed and read on the main thread only. The worker that judges a shot carries it and never looks.
 */
public final class ShotVolley {

    private int flying;
    private final @NotNull Set<UUID> touched = new HashSet<>();

    /** One more projectile of it has been fired. */
    public void fired() {
        flying++;
    }

    /**
     * One of its projectiles has reached somebody, whether or not it was let hurt them.
     *
     * @param side whose side they are on: the player, or their owner when they are a pet
     */
    public void touched(@NotNull UUID side) {
        touched.add(side);
    }

    /** One of its projectiles has stopped, or is no longer followed. */
    public void ended() {
        flying--;
    }

    public boolean hasTouched(@NotNull UUID player) {
        return touched.contains(player);
    }

    /**
     * Whether going past this player can be read as firing at them: not when it reached somebody else
     * and not them. One that reached them too still was, since the harm may have been refused - a kill
     * limit, a protected region - and then the near miss is all there is to say who fired first.
     */
    public boolean mayBeAimedAt(@NotNull UUID player) {
        return touched.isEmpty() || touched.contains(player);
    }

    /** Whether any of it may still hit somebody. */
    public boolean isFlying() {
        return flying > 0;
    }
}
