package net.democracycraft.homelandSecurity.internal.gameplay.roles.victim;

import net.democracycraft.homelandSecurity.api.data.damage.AttackDto;
import net.democracycraft.homelandSecurity.api.data.investigation.clues.corpse.EntityCorpseDto;
import net.democracycraft.homelandSecurity.api.gameplay.corpse.Corpse;
import net.democracycraft.homelandSecurity.api.gameplay.death.cause.DeathCause;
import org.bukkit.Location;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Concrete {@link net.democracycraft.homelandSecurity.api.gameplay.roles.victim.MurderVictim} implementation.
 */
public final class MurderVictimImp extends VictimImp implements net.democracycraft.homelandSecurity.api.gameplay.roles.victim.MurderVictim {

    private final Corpse<EntityCorpseDto> corpse;
    private final DeathCause deathCause;
    private final List<AttackDto> attacks;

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
    public @NotNull Corpse<EntityCorpseDto> getCorpse() {
        return corpse;
    }

    @Override
    public @NotNull DeathCause getDeathCause() {
        return deathCause;
    }

    @Override
    public @NotNull List<AttackDto> getAttacks() {
        return attacks;
    }
}
