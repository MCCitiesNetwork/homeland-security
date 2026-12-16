package com.minecraftcitiesnetwork.homelandsecurity.role.victim;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.corpse.EntityCorpseDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.corpse.Corpse;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.DeathCause;
import com.minecraftcitiesnetwork.homelandsecurity.api.role.victim.MurderVictim;
import org.bukkit.Location;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Concrete {@link MurderVictim} implementation.
 */
public final class MurderVictimImp extends VictimImp implements MurderVictim {

    private final @NotNull Corpse<EntityCorpseDto> corpse;
    private final @NotNull DeathCause deathCause;
    private final @NotNull List<AttackDto> attacks;

    public MurderVictimImp(@NotNull UUID uniqueIdentifier,
                           @NotNull Location locationAtCrime,
                           @NotNull Corpse<EntityCorpseDto> corpse,
                           @NotNull DeathCause deathCause,
                           @NotNull List<AttackDto> attacks) {
        super(uniqueIdentifier, locationAtCrime);
        this.corpse = Objects.requireNonNull(corpse, "corpse");
        this.deathCause = Objects.requireNonNull(deathCause, "deathCause");
        this.attacks = List.copyOf(Objects.requireNonNull(attacks, "attacks"));
    }

    @Override
    public @NotNull Corpse<EntityCorpseDto> corpse() {
        return corpse;
    }

    @Override
    public @NotNull DeathCause deathCause() {
        return deathCause;
    }

    @Override
    public @NotNull List<AttackDto> attacks() {
        return attacks;
    }
}
