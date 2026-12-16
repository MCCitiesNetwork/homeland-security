package com.minecraftcitiesnetwork.homelandsecurity.investigation.fight;

import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.LongSupplier;

/**
 * What was noted about each player on the tick it was noted, and nothing after it.
 * <p>
 * One event often says what the next one on the same tick cannot: a hit says who dealt it and the
 * death that follows does not, a splash says whose potion it was and the effect it applies does not.
 * So the first is noted here and the second asks. Anything noted on an earlier tick is not there to
 * be asked, and is cleared away the next time something is noted. Main thread only.
 *
 * @param <V> what is noted
 */
final class ThisTick<V> {

    private final @NotNull LongSupplier currentTick;
    private final @NotNull Map<UUID, V> noted = new HashMap<>();
    private long notedTick = Long.MIN_VALUE;

    ThisTick(@NotNull LongSupplier currentTick) {
        this.currentTick = Objects.requireNonNull(currentTick, "currentTick");
    }

    void note(@NotNull UUID who, @NotNull V what) {
        long tick = currentTick.getAsLong();
        if (tick != notedTick) {
            noted.clear();
            notedTick = tick;
        }
        noted.put(who, what);
    }

    /** What was noted about them this tick, left there for whoever asks next. */
    @NotNull Optional<V> seen(@NotNull UUID who) {
        return notedTick == currentTick.getAsLong() ? Optional.ofNullable(noted.get(who)) : Optional.empty();
    }

    /** What was noted about them this tick, taken: for what is asked once. */
    @NotNull Optional<V> take(@NotNull UUID who) {
        return notedTick == currentTick.getAsLong() ? Optional.ofNullable(noted.remove(who)) : Optional.empty();
    }
}
