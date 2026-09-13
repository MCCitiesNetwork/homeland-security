package net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.investigation.fight;

import org.jetbrains.annotations.NotNull;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Hits a weapon plugin has reported and the Bukkit damage event has not yet consumed.
 * <p>
 * Keyed by attacker and victim, one entry per pair: a weapon plugin reports a hit and then calls
 * the damage event for it in the same tick, so there is never more than one in flight for a pair.
 * A concurrent map because the plugin's thread is not promised; the reads are on the main thread.
 */
public final class PendingWeaponHits implements WeaponHitContext {

    private final Map<Pair, WeaponHit> pending = new ConcurrentHashMap<>();

    public void store(@NotNull WeaponHit hit) {
        pending.put(new Pair(hit.attacker(), hit.victim()), hit);
    }

    @Override
    public @NotNull Optional<WeaponHit> consume(@NotNull UUID attacker, @NotNull UUID victim, long tick) {
        WeaponHit hit = pending.remove(new Pair(attacker, victim));
        if (hit == null || hit.tick() != tick) return Optional.empty();
        return Optional.of(hit);
    }

    /** How many hits are waiting; for the counters command. */
    public int size() {
        return pending.size();
    }

    private record Pair(UUID attacker, UUID victim) {
    }
}
