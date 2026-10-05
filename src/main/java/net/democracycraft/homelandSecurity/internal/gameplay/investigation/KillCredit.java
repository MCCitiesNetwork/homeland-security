package net.democracycraft.homelandSecurity.internal.gameplay.investigation;

import net.democracycraft.homelandSecurity.api.data.damage.AttackDto;
import net.democracycraft.homelandSecurity.api.data.damage.AttackerAttackDto;
import net.democracycraft.homelandSecurity.api.data.damage.EntityAttackDto;
import net.democracycraft.homelandSecurity.api.data.damage.FightDto;
import net.democracycraft.homelandSecurity.api.data.damage.LethalAttacks;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.UnaryOperator;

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
     * @param killer  whoever dealt the killing blow, or null when nobody did
     */
    public record Credit(@NotNull Set<UUID> killers, @Nullable UUID killer) {

        /** A death that was nobody's doing: a fall nobody sent them on. */
        static final Credit NOBODY = new Credit(Set.of(), null);
    }

    /**
     * Who the kill counts for, or empty when the record cannot say and the server's own killer
     * should stand.
     * <p>
     * The record cannot say when it holds no killing blow at all, and when the blow was an entity
     * with nobody recorded behind it - a block of TNT, a creature. The server credits whoever lit
     * the TNT, and the record does not know who that was.
     *
     * @param playerBehind the player who answers for an attacker: themselves, or a pet's owner;
     *                     null for nobody
     */
    public static @NotNull Optional<Credit> read(
            @NotNull FightDto fight,
            @NotNull UUID victimUniqueIdentifier,
            @NotNull AttributionRule rule,
            @NotNull UnaryOperator<UUID> playerBehind
    ) {
        List<AttackDto> attacksOnVictim = CaseAttribution.attacksOnVictim(fight, victimUniqueIdentifier, rule);
        AttackDto killingBlow = LethalAttacks.lastLethalOn(attacksOnVictim, victimUniqueIdentifier, attacksOnVictim.size());
        if (killingBlow == null) {
            return Optional.empty();
        }
        if (!(killingBlow instanceof AttackerAttackDto blow)) {
            return killingBlow instanceof EntityAttackDto ? Optional.empty() : Optional.of(Credit.NOBODY);
        }

        Set<UUID> killers = new LinkedHashSet<>();
        for (UUID named : CaseAttribution.resolvePerpetratorIds(attacksOnVictim, victimUniqueIdentifier, rule)) {
            UUID player = playerBehind.apply(named);
            // An owner whose pet turned on them did not kill themselves.
            if (player != null && !player.equals(victimUniqueIdentifier)) {
                killers.add(player);
            }
        }

        UUID killer = playerBehind.apply(blow.getAttackerUniqueIdentifier());
        return Optional.of(new Credit(Set.copyOf(killers), victimUniqueIdentifier.equals(killer) ? null : killer));
    }
}
