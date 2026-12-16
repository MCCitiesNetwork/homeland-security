package com.minecraftcitiesnetwork.homelandsecurity.investigation.fight;

import com.minecraftcitiesnetwork.homelandsecurity.api.data.LocationDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.data.TimestampDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.RecordedWeaponAttack;
import org.jetbrains.annotations.NotNull;

import java.io.Serial;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

/**
 * A blow as production records it, counting every time a rule reads what the rules judge a hit by:
 * who answers on either side, the lives and the time. A cost test counts these instead of timing a
 * rule, so a busy machine cannot fail it and a rule that reads every hit again for each hit can.
 */
final class CountedHit extends RecordedWeaponAttack {

    @Serial
    private static final long serialVersionUID = 1L;

    private final transient @NotNull AtomicLong reads;

    CountedHit(@NotNull AtomicLong reads, @NotNull TimestampDto timestamp, @NotNull UUID attacker, @NotNull UUID victim,
               @NotNull LocationDto location, boolean lethal) {
        super(timestamp, attacker, victim, location, true, 4.0D, lethal, new byte[] {1});
        this.reads = reads;
    }

    @Override
    public @NotNull Optional<UUID> answeringAttacker() {
        reads.incrementAndGet();
        return super.answeringAttacker();
    }

    @Override
    public @NotNull UUID answeringVictim() {
        reads.incrementAndGet();
        return super.answeringVictim();
    }

    @Override
    public @NotNull OptionalInt attackerLife() {
        reads.incrementAndGet();
        return super.attackerLife();
    }

    @Override
    public @NotNull OptionalInt victimSideLife() {
        reads.incrementAndGet();
        return super.victimSideLife();
    }

    @Override
    public @NotNull TimestampDto timestamp() {
        reads.incrementAndGet();
        return super.timestamp();
    }
}
