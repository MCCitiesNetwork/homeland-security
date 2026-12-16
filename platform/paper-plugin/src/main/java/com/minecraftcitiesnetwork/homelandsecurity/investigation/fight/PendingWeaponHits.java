package com.minecraftcitiesnetwork.homelandsecurity.investigation.fight;

import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BooleanSupplier;

/**
 * Hits a weapon plugin has reported and the Bukkit damage event has not yet consumed.
 * <p>
 * Keyed by attacker and victim, one entry per pair: a weapon plugin reports a hit and then calls
 * the damage event for it in the same tick, so there is never more than one in flight for a pair.
 * A plain map, used on the main thread only. A hit is paired with its damage event by the tick,
 * which only means anything there. Both sides are Bukkit events: WeaponMechanics' events are
 * synchronous ({@code WeaponEvent} is an {@code EntityEvent}), and Paper refuses to call a
 * synchronous event off the main thread unless the server is stopping, so no handler that stores
 * a hit runs anywhere else while it matters. Every call still asks, so a wrong assumption fails at
 * once and not as a shooting written as a punch.
 */
public final class PendingWeaponHits implements WeaponHitContext {

    private final @NotNull Map<Pair, WeaponHit> pending = new HashMap<>();
    private final @NotNull BooleanSupplier onMainThread;

    /** @param onMainThread whether the calling thread is the server's main thread */
    public PendingWeaponHits(@NotNull BooleanSupplier onMainThread) {
        this.onMainThread = onMainThread;
    }

    private void requireMainThread() {
        if (!onMainThread.getAsBoolean()) {
            throw new IllegalStateException("Weapon hits are paired with damage on the main thread only.");
        }
    }

    public void store(@NotNull WeaponHit hit) {
        requireMainThread();
        pending.put(new Pair(hit.attacker(), hit.victim()), hit);
    }

    @Override
    public @NotNull Optional<WeaponHit> consume(@NotNull UUID attacker, @NotNull UUID victim, long tick) {
        requireMainThread();
        WeaponHit hit = pending.remove(new Pair(attacker, victim));
        if (hit == null || hit.tick() != tick) return Optional.empty();
        return Optional.of(hit);
    }

    /** How many hits are waiting; for the counters command. */
    public int size() {
        requireMainThread();
        return pending.size();
    }

    private record Pair(@NotNull UUID attacker, @NotNull UUID victim) {
    }
}
