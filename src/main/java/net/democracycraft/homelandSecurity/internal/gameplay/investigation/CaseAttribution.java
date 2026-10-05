package net.democracycraft.homelandSecurity.internal.gameplay.investigation;

import net.democracycraft.homelandSecurity.api.data.damage.AttackDto;
import net.democracycraft.homelandSecurity.api.data.damage.AttackerAttackDto;
import net.democracycraft.homelandSecurity.api.data.damage.FightDto;
import net.democracycraft.homelandSecurity.api.data.damage.LethalAttacks;
import org.jetbrains.annotations.NotNull;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * What a murder case is about, and who it can honestly name for it.
 * <p>
 * Internal on purpose. These are not a contract - nothing implements or overrides them - they are
 * the policy deciding who gets arrested, and it is policy the server is expected to tune. Published
 * from {@code api/} the shape of the formula was part of the surface other plugins compile against,
 * so changing how blame is weighed would have been a breaking change to them.
 */
public final class CaseAttribution {

    private CaseAttribution() {
    }


    /**
     * Who a case names.
     * <p>
     * Scoped to the victim, because a fight is not a duel. It holds every hit between everyone drawn
     * into it, so "was in the fight" made suspects of bystanders who never touched the deceased -
     * and since solving a case awards a wanted point to every suspect, it got them arrested for a
     * murder they were nowhere near.
     * <p>
     * Scoped in time, because a fight outlives the people who leave it. One that stays alive around
     * a victim - other people still swinging in it - kept a hit from twenty minutes ago on the
     * record, so somebody who punched them and walked away answered for the cactus they died on.
     * <p>
     * And weighed, because landing a hit is not killing somebody. A tap for half a heart carried the
     * same charge as the blow that killed them. The killer is always named; everybody else has to
     * have dealt a real share of the damage, measured against an even split of what the players
     * present actually did - a fixed threshold excuses a large enough group, since eight people
     * killing somebody together are an eighth each.
     * <p>
     * Nobody is named at all when the killing blow was not a player's. Beating somebody to their
     * last heart is not killing them if a cactus does it.
     * <p>
     * Unless a player put them on the cactus. A hazard that hurt them just after somebody knocked,
     * pulled or launched them is recorded as that player's attack, so it is a killing blow with an
     * attacker and damage with an owner, and needs nothing said about it here. When a hazard is
     * somebody's doing is {@link HazardBlame}'s to decide, at the time, and not this rule's.
     * <p>
     * A miss is not enough either. A projectile that landed near somebody is recorded against them so
     * that the arrow can become evidence, and an arrow at the scene is not a killing.
     *
     * @param fight the fight the case was built from
     * @param victimUniqueIdentifier the deceased, who is never their own perpetrator
     * @param rule how far back hits count and how much of a share is a share
     */
    public static @NotNull Set<UUID> resolvePerpetratorIds(
            @NotNull FightDto fight,
            @NotNull UUID victimUniqueIdentifier,
            @NotNull AttributionRule rule
    ) {
        return resolvePerpetratorIds(attacksOnVictim(fight, victimUniqueIdentifier, rule), victimUniqueIdentifier, rule);
    }

    /**
     * As {@link #resolvePerpetratorIds(FightDto, UUID, AttributionRule)}, for a caller that has
     * already worked out {@link #attacksOnVictim}. Both call sites build that list to show the case
     * before asking who it charges, and the pair recomputed it a second time from the same inputs.
     *
     * @param attacksOnVictim the landed hits on the deceased inside the window, in the order dealt
     */
    public static @NotNull Set<UUID> resolvePerpetratorIds(
            @NotNull List<AttackDto> attacksOnVictim,
            @NotNull UUID victimUniqueIdentifier,
            @NotNull AttributionRule rule
    ) {
        if (!(LethalAttacks.lastLethalOn(attacksOnVictim, victimUniqueIdentifier, attacksOnVictim.size())
                instanceof AttackerAttackDto killingBlow)) {
            return Set.of(); // a fall nobody sent them on, a mob, a cactus: nobody killed them
        }
        UUID killer = killingBlow.getAttackerUniqueIdentifier();

        Map<UUID, Double> damageByAttacker = new LinkedHashMap<>();
        for (AttackDto attack : attacksOnVictim) {
            if (!(attack instanceof AttackerAttackDto attackerAttack)) {
                continue;
            }
            UUID attacker = attackerAttack.getAttackerUniqueIdentifier();
            if (attacker == null || victimUniqueIdentifier.equals(attacker)) {
                continue;
            }
            damageByAttacker.merge(attacker, attack.getDamage(), Double::sum);
        }
        if (damageByAttacker.isEmpty()) {
            return Set.of();
        }

        double fairShare = damageByAttacker.values().stream().mapToDouble(Double::doubleValue).average().orElse(0.0D);
        double bar = rule.fairShareFraction() * fairShare;

        Set<UUID> out = new LinkedHashSet<>();
        for (Map.Entry<UUID, Double> dealt : damageByAttacker.entrySet()) {
            // The killer is named whatever they dealt: they are the reason this is a death.
            if (dealt.getKey().equals(killer) || dealt.getValue() >= bar) {
                out.add(dealt.getKey());
            }
        }
        return out;
    }

    /**
     * The hits this case is actually about: the ones that landed on the deceased, close enough to
     * their death to have been part of it.
     * <p>
     * What a suspect screen counts, damages and reads a weapon off. Handed the whole fight it counted
     * their hits on everybody present, so a suspect's tally described their afternoon rather than
     * this death.
     */
    public static @NotNull List<AttackDto> attacksOnVictim(
            @NotNull FightDto fight,
            @NotNull UUID victimUniqueIdentifier,
            @NotNull AttributionRule rule
    ) {
        List<AttackDto> landed = fight.getAttacks().stream()
                .filter(AttackDto::wasHit)
                .filter(attack -> victimUniqueIdentifier.equals(attack.getVictimUniqueIdentifier()))
                .toList();

        if (rule.windowMs() <= 0L || landed.isEmpty()) {
            return landed;
        }

        // Measured back from the last hit they took rather than from the clock, so a case reopened
        // days later reads the same as it did at the graveside.
        // The survivors are always a suffix, because the hits are in the order they were dealt -
        // so this walks back to where the window opens rather than re-scanning and re-copying.
        long lastHitAt = landed.get(landed.size() - 1).getTimestamp().toEpochMilliUtc();
        int from = landed.size();
        while (from > 0 && lastHitAt - landed.get(from - 1).getTimestamp().toEpochMilliUtc() <= rule.windowMs()) {
            from--;
        }
        return landed.subList(from, landed.size());
    }

    /**
     * The exchange the case is about: every hit with the deceased on one end of it, either end.
     * <p>
     * Wider than {@link #attacksOnVictim} on purpose. Blame needs the hits that landed on them, but
     * a case file needs the exchange read both ways - what they did back is how a detective tells a
     * murder from a fight somebody lost. Anything with neither end on the deceased belongs to some
     * other quarrel that happened to be near enough to share a fight, and does not belong on this
     * case at all.
     */
    public static @NotNull List<AttackDto> attacksInvolving(@NotNull FightDto fight, @NotNull UUID victimUniqueIdentifier) {
        return fight.getAttacks().stream()
                .filter(attack -> victimUniqueIdentifier.equals(attack.getVictimUniqueIdentifier())
                        || (attack instanceof AttackerAttackDto attackerAttack
                                && victimUniqueIdentifier.equals(attackerAttack.getAttackerUniqueIdentifier())))
                .toList();
    }

    /**
     * Everyone the case can honestly say was part of this death: the people on either end of
     * {@link #attacksInvolving}, the deceased included.
     * <p>
     * Not the fight's involved players. A fight collects everyone it ever touched, so a case screen
     * reading "who was in it" off that named bystanders as parties to a murder they were nowhere
     * near - and named them under a heading that reads as a finding.
     */
    public static @NotNull Set<UUID> caseParticipantIds(@NotNull FightDto fight, @NotNull UUID victimUniqueIdentifier) {
        Set<UUID> out = new LinkedHashSet<>();
        for (AttackDto attack : attacksInvolving(fight, victimUniqueIdentifier)) {
            if (attack instanceof AttackerAttackDto attackerAttack) {
                out.add(attackerAttack.getAttackerUniqueIdentifier());
            }
            out.add(attack.getVictimUniqueIdentifier());
        }
        return out;
    }
}
