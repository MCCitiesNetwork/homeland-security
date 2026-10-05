package net.democracycraft.homelandSecurity.internal.gameplay.investigation;

import net.democracycraft.homelandSecurity.api.data.damage.AttackerAttackDto;
import net.democracycraft.homelandSecurity.api.data.damage.AttackDto;
import net.democracycraft.homelandSecurity.api.data.damage.FightDto;
import net.democracycraft.homelandSecurity.api.data.damage.LethalAttacks;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Determines whether a killing was defence - of the killer themselves, or of somebody the deceased
 * was attacking - based on recorded fight data.
 */
public final class SelfDefenceResolver {

    private SelfDefenceResolver() {
    }

    /**
     * A death is self-defence when the person who killed them was defending: the deceased struck
     * them first, or they stepped in while the deceased was attacking somebody else. See
     * {@link #wasDefending}.
     * <p>
     * Read off the exchanges of the people involved alone. A fight holds every hit between everyone
     * drawn into it, so taking "the first hit of the fight" meant a brawl that opened with two other
     * people trading blows decided whether this killing was self-defence.
     * <p>
     * Ordering is the recorded attack list order, which is the order the hits were dealt - true at
     * recording time, and made true again on load by the DTO builder sorting what the database
     * returns.
     */
    public static boolean isSelfDefence(
            @NotNull FightDto fight,
            @NotNull UUID deceasedUniqueIdentifier,
            @NotNull AttributionRule rule
    ) {
        Objects.requireNonNull(rule, "rule");

        Killing killing = killingOf(fight, deceasedUniqueIdentifier);
        if (killing == null) {
            return false;
        }

        UUID killer = attackerOf(killing.attacks().get(killing.killingBlow()));
        if (killer == null) {
            // Killed by a fall, a fire, a mob: nobody defended themselves.
            return false;
        }

        return wasDefending(killing, deceasedUniqueIdentifier, killer, rule);
    }

    /**
     * Whether this participant's part in the death was defence: the deceased struck them first, or
     * they stepped in against the deceased while the deceased was attacking somebody else.
     * <p>
     * Asked of each participant, because a killing in self-defence does not launder everybody else's
     * part in it. Three players: A opens on B, B runs and opens on C, C kills B. C defended
     * themselves; A did not, and A's share of the damage is still A's.
     * <p>
     * A opens on B, and C - whom A never touched - steps in and kills A. C defended B. Players near
     * a fight are told exactly this when A opens on B, so the rule has to keep that promise.
     * <p>
     * Stepping in counts only under two conditions. The deceased must have started the exchange with
     * the person being defended: somebody hitting back at their own attacker is defending
     * themselves, and joining in against them is joining the attack. And that exchange must still
     * have been going when the participant's first blow landed - no lull longer than the window
     * between the deceased's last blow on that person and the participant stepping in.
     * <p>
     * A server can switch stepping in off ({@link AttributionRule#defendOthers}). Then only the first
     * form counts: the deceased struck this participant first.
     */
    public static boolean wasDefending(
            @NotNull FightDto fight,
            @NotNull UUID deceasedUniqueIdentifier,
            @NotNull UUID participantUniqueIdentifier,
            @NotNull AttributionRule rule
    ) {
        Objects.requireNonNull(participantUniqueIdentifier, "participantUniqueIdentifier");
        Objects.requireNonNull(rule, "rule");

        Killing killing = killingOf(fight, deceasedUniqueIdentifier);
        return killing != null && wasDefending(killing, deceasedUniqueIdentifier, participantUniqueIdentifier, rule);
    }

    /**
     * Whether a bystander who stepped in against the attacker now would be judged as defending the
     * attacker's target - who the players near an opening blow are told may step in.
     * <p>
     * Asked at the attacker's opening blow, the last attack in the fight. Yes unless the bystander is
     * already in an exchange with the attacker that is still going: {@link #wasDefending} judges
     * stepping in from the first blow of the bystander's own exchange with the attacker, and that
     * exchange would have begun before this attack. One whose exchange with the attacker has lapsed
     * starts afresh, and may step in like anybody else.
     * <p>
     * The attacker stands in the deceased's place, because that is who they would be if the
     * bystander killed them.
     */
    public static boolean mayStepIn(
            @NotNull FightDto fight,
            @NotNull UUID attackerUniqueIdentifier,
            @NotNull UUID bystanderUniqueIdentifier,
            @NotNull AttributionRule rule
    ) {
        Objects.requireNonNull(fight, "fight");
        Objects.requireNonNull(attackerUniqueIdentifier, "attackerUniqueIdentifier");
        Objects.requireNonNull(bystanderUniqueIdentifier, "bystanderUniqueIdentifier");
        Objects.requireNonNull(rule, "rule");

        // Nobody is promised what the rule would not keep.
        if (!rule.defendOthers()) {
            return false;
        }

        List<AttackDto> attacks = List.copyOf(fight.getAttacks());
        if (attacks.isEmpty()) {
            return false;
        }

        int openingBlow = attacks.size() - 1;
        int attackersLastDeath = LethalAttacks.lastLethalIndexOn(attacks, attackerUniqueIdentifier, attacks.size());
        return exchange(attacks, attackersLastDeath, openingBlow, attackerUniqueIdentifier, bystanderUniqueIdentifier, rule) == null;
    }

    /**
     * The killing being judged, or null when nothing in the fight killed the deceased.
     * <p>
     * A fight outlives a death that opened no case - a consented duel, a death in a world that makes
     * no cases - so the killing being judged is the last one, and the exchange that led to it starts
     * after any earlier death of the same player.
     */
    private static @Nullable Killing killingOf(@NotNull FightDto fight, @NotNull UUID deceasedUniqueIdentifier) {
        Objects.requireNonNull(fight, "fight");
        Objects.requireNonNull(deceasedUniqueIdentifier, "deceasedUniqueIdentifier");

        List<AttackDto> attacks = List.copyOf(fight.getAttacks());

        int killingBlow = LethalAttacks.lastLethalIndexOn(attacks, deceasedUniqueIdentifier, attacks.size());
        if (killingBlow < 0) {
            return null;
        }

        int previousDeath = LethalAttacks.lastLethalIndexOn(attacks, deceasedUniqueIdentifier, killingBlow);
        return new Killing(attacks, killingBlow, previousDeath);
    }

    private static boolean wasDefending(
            @NotNull Killing killing,
            @NotNull UUID deceasedUniqueIdentifier,
            @NotNull UUID participantUniqueIdentifier,
            @NotNull AttributionRule rule
    ) {
        Exchange withParticipant = exchange(killing.attacks(), killing.previousDeath(), killing.killingBlow(),
                deceasedUniqueIdentifier, participantUniqueIdentifier, rule);
        if (withParticipant == null) {
            return false;
        }
        if (withParticipant.deceasedStruckFirst()) {
            return true;
        }
        if (!rule.defendOthers()) {
            return false; // the server does not count stepping in for somebody else as defence
        }

        // The participant struck first, so the only defence left is of somebody else: somebody the
        // deceased had already started on, in an exchange still going when the participant stepped in.
        int steppedIn = withParticipant.firstBlow();
        for (UUID defended : struckByTheDeceased(killing, steppedIn, deceasedUniqueIdentifier, participantUniqueIdentifier)) {
            Exchange defendedExchange = exchange(killing.attacks(), killing.previousDeath(), steppedIn,
                    deceasedUniqueIdentifier, defended, rule);
            if (defendedExchange != null && defendedExchange.deceasedStruckFirst()) {
                return true;
            }
        }

        return false;
    }

    /** Everyone the deceased struck or fired on before this blow, other than the participant. */
    private static @NotNull Set<UUID> struckByTheDeceased(
            @NotNull Killing killing,
            int before,
            @NotNull UUID deceasedUniqueIdentifier,
            @NotNull UUID participantUniqueIdentifier
    ) {
        Set<UUID> struck = new LinkedHashSet<>();
        for (int index = killing.previousDeath() + 1; index < before; index++) {
            AttackDto attack = killing.attacks().get(index);
            UUID victim = attack.getVictimUniqueIdentifier();
            if (deceasedUniqueIdentifier.equals(attackerOf(attack))
                    && !victim.equals(deceasedUniqueIdentifier)
                    && !victim.equals(participantUniqueIdentifier)) {
                struck.add(victim);
            }
        }
        return struck;
    }

    /**
     * The unbroken exchange between the deceased and one other person, walked back from the blow at
     * {@code from}: every hit or shot between the two of them until they went a whole window without
     * one. Null when there is none.
     * <p>
     * A miss counts here even though it never counts toward a suspect list or a killing blow: firing
     * on somebody is starting something with them whether or not the shot lands, and judging
     * otherwise let a shooter who missed once and was killed before a second shot land the "murder"
     * verdict on whoever stopped them.
     * <p>
     * A fight stays alive as long as anybody in it keeps swinging, so without a limit a punch thrown
     * twenty minutes earlier - by people who had since walked away - decided this verdict. But the
     * limit is on the lull, not on the distance from the death: cut at a flat window back from the
     * death, a fight that never stopped lost its opening blow, and whichever blow followed was read
     * as the start.
     */
    private static @Nullable Exchange exchange(
            @NotNull List<AttackDto> attacks,
            int previousDeath,
            int from,
            @NotNull UUID deceasedUniqueIdentifier,
            @NotNull UUID otherUniqueIdentifier,
            @NotNull AttributionRule rule
    ) {
        long reachedBackTo = attacks.get(from).getTimestamp().toEpochMilliUtc();
        Exchange earliest = null;

        for (int index = from; index > previousDeath; index--) {
            AttackDto attack = attacks.get(index);

            UUID attacker = attackerOf(attack);
            if (attacker == null) {
                continue;
            }

            UUID victim = attack.getVictimUniqueIdentifier();
            boolean deceasedStruck = deceasedUniqueIdentifier.equals(attacker) && otherUniqueIdentifier.equals(victim);
            boolean otherStruck = otherUniqueIdentifier.equals(attacker) && deceasedUniqueIdentifier.equals(victim);
            if (!deceasedStruck && !otherStruck) {
                continue;
            }

            long struckAt = attack.getTimestamp().toEpochMilliUtc();
            if (rule.windowMs() > 0L && reachedBackTo - struckAt > rule.windowMs()) {
                break;
            }

            reachedBackTo = struckAt;
            earliest = new Exchange(index, deceasedStruck);
        }

        return earliest;
    }

    private static @Nullable UUID attackerOf(@NotNull AttackDto attack) {
        return attack instanceof AttackerAttackDto attackerAttack
                ? attackerAttack.getAttackerUniqueIdentifier()
                : null;
    }

    /**
     * @param attacks       the fight's attacks, in the order they were dealt
     * @param killingBlow   the index of the blow that killed the deceased
     * @param previousDeath the index of the deceased's death before that one, or -1
     */
    private record Killing(@NotNull List<AttackDto> attacks, int killingBlow, int previousDeath) {
    }

    /**
     * @param firstBlow           the index of the exchange's opening blow
     * @param deceasedStruckFirst whether the deceased dealt it
     */
    private record Exchange(int firstBlow, boolean deceasedStruckFirst) {
    }
}
