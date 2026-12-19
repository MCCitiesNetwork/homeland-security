package com.minecraftcitiesnetwork.homelandsecurity.investigation.intent;

import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Puts each projectile in the volley it was fired in. Nothing the server or WeaponMechanics reports
 * ties the pellets of one blast together, but they all leave on the tick the trigger was pulled, so a
 * volley is what one player fired on one tick. Main thread only.
 */
public final class ShotVolleys {

    /** The volleys of {@link #tick} alone: one fired earlier takes no more projectiles. */
    private final @NotNull Map<UUID, ShotVolley> byShooter = new HashMap<>();
    private long tick = Long.MIN_VALUE;

    /** The volley a projectile fired now belongs to, counting the projectile into it. */
    public @NotNull ShotVolley fired(@NotNull UUID shooter, long now) {
        if (now != tick) {
            byShooter.clear();
            tick = now;
        }
        ShotVolley volley = byShooter.computeIfAbsent(shooter, _ -> new ShotVolley());
        volley.fired();
        return volley;
    }
}
