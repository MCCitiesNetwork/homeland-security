package com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.FightDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.LethalAttacks;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Who a kill counts for, read off the same record and by the same rule as who the case names.
 * <p>
 * The kill limit used to count the server's own killer: the last player to have hurt the victim in
 * the five seconds before they died. That is a different rule from the case's, so the two
 * disagreed. Somebody punched who then walked off a cliff was nobody's murder and the puncher's
 * kill. Eight people killing somebody together were eight suspects and one kill.
 * <p>
 * Internal, like the rest of attribution: it is policy the server tunes.
 */
public final class KillCredit {

    private KillCredit() {
    }

    /**
     * @param killers everyone the kill counts for: the killer, and anyone else who did a fair
     *                share. Empty when nobody killed them
     * @param killer  whoever dealt the killing blow, or empty when nobody did
     */
    public record Credit(@NotNull Set<UUID> killers, @NotNull Optional<UUID> killer) {
    }

    /**
     * Who the kill counts for, or empty when the fight records no killing blow at all and the
     * server's own killer should stand.
     * <p>
     * Everyone the case would name, read off who answers for each hit: a pet's kill is its owner's
     * and a TNT killing its lighter's, because the hit says so. A blow nobody answers for - a
     * creature's, a fall of their own - is nobody's kill unless a player did a fair share of the
     * damage before it.
     */
    public static @NotNull Optional<Credit> read(
            @NotNull FightDto fight,
            @NotNull UUID victimUniqueIdentifier,
            @NotNull AttributionRule rule
    ) {
        List<AttackDto> attacksOnVictim = CaseAttribution.attacksOnVictim(fight, victimUniqueIdentifier, rule);
        return LethalAttacks.lastLethalOn(attacksOnVictim, victimUniqueIdentifier, attacksOnVictim.size())
                .map(killingBlow -> {
                    // The rule names whoever answers, so there is nobody behind a name to look for.
                    Set<UUID> killers = CaseAttribution.resolvePerpetratorIds(attacksOnVictim, victimUniqueIdentifier, rule);
                    Optional<UUID> killer = CaseAttribution.answerableFor(killingBlow)
                            .filter(answering -> !victimUniqueIdentifier.equals(answering));
                    return new Credit(Set.copyOf(killers), killer);
                });
    }
}
