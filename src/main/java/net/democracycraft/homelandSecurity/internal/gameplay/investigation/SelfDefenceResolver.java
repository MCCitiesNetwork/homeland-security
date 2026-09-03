package net.democracycraft.homelandSecurity.internal.gameplay.investigation;

import net.democracycraft.homelandSecurity.api.data.damage.AttackerAttackDto;
import net.democracycraft.homelandSecurity.api.data.damage.AttackDto;
import net.democracycraft.homelandSecurity.api.data.damage.FightDto;
import net.democracycraft.homelandSecurity.api.data.damage.LethalAttacks;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Determines whether a murder should be marked as self-defence based on recorded fight data.
 */
public final class SelfDefenceResolver {

    private SelfDefenceResolver() {
    }

    /**
     * A death is self-defence when the deceased struck the person who killed them first, within the
     * exchange that killed them.
     * <p>
     * Read off the exchange between those two alone. A fight holds every hit between everyone drawn
     * into it, so taking "the first hit of the fight" meant a brawl that opened with two other
     * people trading blows decided whether this killing was self-defence.
     * <p>
     * Ordering is the recorded attack list order, which is the order the hits were dealt.
     */
    public static boolean isSelfDefence(
            @NotNull FightDto fight,
            @NotNull UUID deceasedUniqueIdentifier,
            @NotNull AttributionRule rule
    ) {
        Objects.requireNonNull(fight, "fight");
        Objects.requireNonNull(deceasedUniqueIdentifier, "deceasedUniqueIdentifier");
        Objects.requireNonNull(rule, "rule");

        List<AttackDto> attacks = List.copyOf(fight.getAttacks());

        // A fight outlives a death that opened no case - a consented duel, a death in a world that
        // makes no cases - so the killing being judged is the last one, and the exchange that led to
        // it starts after any earlier death of the same player.
        int killingBlow = LethalAttacks.lastLethalIndexOn(attacks, deceasedUniqueIdentifier, attacks.size());
        if (killingBlow < 0) {
            return false;
        }

        UUID killer = attackerOf(attacks.get(killingBlow));
        if (killer == null) {
            // Killed by a fall, a fire, a mob: nobody defended themselves.
            return false;
        }

        int previousDeath = LethalAttacks.lastLethalIndexOn(attacks, deceasedUniqueIdentifier, killingBlow);

        // The same window blame is scoped by, for the same reason. A fight stays alive as long as
        // anybody in it keeps swinging, so without this a punch thrown twenty minutes earlier - by
        // people who had since walked away - decided whether this killing was self-defence, while
        // the charges arising from it were being weighed on the last thirty seconds.
        long killedAt = attacks.get(killingBlow).getTimestamp().toEpochMilliUtc();

        for (int index = previousDeath + 1; index <= killingBlow; index++) {
            AttackDto attack = attacks.get(index);
            if (!attack.wasHit()) {
                continue;
            }
            if (rule.windowMs() > 0L
                    && killedAt - attack.getTimestamp().toEpochMilliUtc() > rule.windowMs()) {
                continue;
            }

            UUID attacker = attackerOf(attack);
            if (attacker == null) {
                continue;
            }

            UUID victim = attack.getVictimUniqueIdentifier();

            if (deceasedUniqueIdentifier.equals(attacker) && killer.equals(victim)) {
                return true;
            }

            if (killer.equals(attacker) && deceasedUniqueIdentifier.equals(victim)) {
                return false;
            }
        }

        return false;
    }

    private static @Nullable UUID attackerOf(@NotNull AttackDto attack) {
        return attack instanceof AttackerAttackDto attackerAttack
                ? attackerAttack.getAttackerUniqueIdentifier()
                : null;
    }
}
