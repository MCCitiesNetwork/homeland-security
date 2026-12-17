package com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AnonymousProjectileAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AttackerAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.EntityAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.FightDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.LethalAttacks;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.ProjectileAttackDto;
import org.jetbrains.annotations.NotNull;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.UUID;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.HitLives;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.hazard.HazardBlame;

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
     * The rule is the same whoever dealt the killing blow. What nobody answers for - a creature, a
     * fall nobody sent them on, a cactus - is one more dealer in the split, and the one that is
     * never named. So somebody beaten to their last heart and finished by a zombie was killed by
     * the player who did the damage, and somebody tapped who then walked off a cliff was not: the
     * fall did the damage. Without the world in the split, that tap was all the damage any player
     * did, and a murder.
     * <p>
     * A cactus a player put them on is that player's. A hazard that hurt them just after somebody knocked,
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
        // Nothing on record killed them.
        return LethalAttacks.lastLethalOn(attacksOnVictim, victimUniqueIdentifier, attacksOnVictim.size())
                .map(killingBlow -> perpetratorIds(attacksOnVictim, killingBlow, victimUniqueIdentifier, rule))
                .orElseGet(Set::of);
    }

    private static @NotNull Set<UUID> perpetratorIds(
            @NotNull List<AttackDto> attacksOnVictim,
            @NotNull AttackDto killingBlow,
            @NotNull UUID victimUniqueIdentifier,
            @NotNull AttributionRule rule
    ) {
        // Who answers for a hit, not who dealt it: a pet's damage is its owner's and adds to theirs,
        // lit TNT is its lighter's, and nobody answers for a hit that was lawful.
        UUID killerId = answerableFor(killingBlow).orElse(null);

        // What nobody answers for - a creature, a fall nobody sent them on, a cactus - is one more
        // dealer in the split, and the one that is never named.
        double worldDamage = 0.0D;
        Map<UUID, Double> damageByAttacker = new LinkedHashMap<>();
        for (AttackDto attack : attacksOnVictim) {
            Optional<UUID> attacker = answerableFor(attack).filter(answering -> !victimUniqueIdentifier.equals(answering));
            if (attacker.isEmpty()) {
                worldDamage += attack.damage();
            } else {
                damageByAttacker.merge(attacker.orElseThrow(), attack.damage(), Double::sum);
            }
        }
        if (damageByAttacker.isEmpty()) {
            return Set.of();
        }

        double total = worldDamage + damageByAttacker.values().stream().mapToDouble(Double::doubleValue).sum();
        int dealers = damageByAttacker.size() + (worldDamage > 0.0D ? 1 : 0);
        double bar = rule.fairShareFraction() * (total / dealers);

        Set<UUID> out = new LinkedHashSet<>();
        for (Map.Entry<UUID, Double> dealt : damageByAttacker.entrySet()) {
            // The killer is named whatever they dealt: they are the reason this is a death.
            if (dealt.getKey().equals(killerId) || dealt.getValue() >= bar) {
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
        List<AttackDto> landed = fight.attacks().stream()
                .filter(AttackDto::wasHit)
                .filter(attack -> victimUniqueIdentifier.equals(attack.victimUniqueIdentifier()))
                .toList();

        // A fight outlives a death in it, so the hits of an earlier life are still there. They are
        // no part of this death.
        landed = LethalAttacks.lifeEndingInDeath(landed, victimUniqueIdentifier);
        landed = ofTheLifeThatEnded(landed, victimUniqueIdentifier);

        if (rule.windowMs() <= 0L || landed.isEmpty()) {
            return landed;
        }

        // Measured back from the last hit they took rather than from the clock, so a case reopened
        // days later reads the same as it did at the graveside.
        // The survivors are always a suffix, because the hits are in the order they were dealt -
        // so this walks back to where the window opens rather than re-scanning and re-copying.
        long lastHitAt = landed.get(landed.size() - 1).timestamp().toEpochMilliUtc();
        int from = landed.size();
        while (from > 0 && lastHitAt - landed.get(from - 1).timestamp().toEpochMilliUtc() <= rule.windowMs()) {
            from--;
        }
        return landed.subList(from, landed.size());
    }

    /**
     * The hits on the life the killing blow ended, by the life each hit says it landed on: a death the
     * fight does not hold - their own TNT, which is written nowhere - still ends a life, and what
     * landed before it is no part of this death. A pet's hits say nothing of a life of its own, and a
     * fight stored before lives were kept says nothing at all: those are taken as they are.
     */
    private static @NotNull List<AttackDto> ofTheLifeThatEnded(@NotNull List<AttackDto> landed, @NotNull UUID victim) {
        Optional<AttackDto> killingBlow = LethalAttacks.lastLethalOn(landed, victim, landed.size())
                .filter(HitLives::isRecorded);
        OptionalInt life = killingBlow.map(blow -> HitLives.of(blow, victim)).orElse(OptionalInt.empty());
        if (life.isEmpty()) {
            return landed;
        }
        return landed.stream()
                .filter(attack -> HitLives.of(attack, victim).orElse(life.getAsInt()) == life.getAsInt())
                .toList();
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
        // From after their earlier death in this fight, if they had one: the hits of an earlier
        // life are another case's, or none.
        return LethalAttacks.lifeEndingInDeath(List.copyOf(fight.attacks()), victimUniqueIdentifier).stream()
                .filter(attack -> isOnEitherEnd(attack, victimUniqueIdentifier))
                .toList();
    }

    /**
     * Whether somebody was on either end of an attack: dealt it or took it themselves, or answers
     * for the pet that did. Blame and self-defence read a pet's bite as its owner's, and the file has
     * to hold what they are read from.
     */
    private static boolean isOnEitherEnd(@NotNull AttackDto attack, @NotNull UUID who) {
        return who.equals(attack.victimUniqueIdentifier())
                || who.equals(attack.answeringVictim())
                || attack.answeringAttacker().equals(Optional.of(who))
                || (attack instanceof AttackerAttackDto attackerAttack && who.equals(attackerAttack.attackerUniqueIdentifier()));
    }

    /**
     * Who is to answer for an attack when blame is worked out, or empty when nobody is: nobody
     * answers for it at all, or it was lawful. Either way its damage is the world's in the split.
     */
    public static @NotNull Optional<UUID> answerableFor(@NotNull AttackDto attack) {
        return attack.wasLawful() ? Optional.empty() : attack.answeringAttacker();
    }

    /** The name an attack keeps when a bed or a respawn anchor somebody set off dealt it. */
    public static final @NotNull String SET_OFF_RESPAWN_POINT = "RESPAWN_POINT";

    /** What blows up, by the name an attack keeps for the entity that dealt it. */
    private static final @NotNull Set<String> EXPLOSIVES = Set.of("TNT", "TNT_MINECART", "END_CRYSTAL", SET_OFF_RESPAWN_POINT);

    /**
     * The name an attack keeps when Thorns armour dealt it. Nobody answers for it: its wearer swung
     * nothing, and whoever struck them hurt themselves on it. {@code AttackRowMapper} reads a stored row
     * of it by the same name.
     */
    public static final @NotNull String THORNS = "THORNS";

    /** Whether Thorns armour dealt an attack. It leaves nothing to find: its wearer did nothing. */
    public static boolean isThorns(@NotNull AttackDto attack) {
        return attack instanceof EntityAttackDto dealt && THORNS.equals(dealt.entityType());
    }

    /**
     * Whether an attack a player dealt through something else leaves something at the scene. All
     * do but Thorns, whose wearer did nothing.
     */
    public static boolean leavesEvidence(@NotNull AttackDto attack) {
        return isIndirect(attack) && !isThorns(attack);
    }

    /**
     * Whether a player dealt an attack through something else: no attacker of its own, and a
     * player who answers for it. TNT they lit, a crystal they set off, lightning they called down,
     * a potion cloud of theirs. A creature's hit and a trap have nobody.
     * <p>
     * A shot written with no shooter on it is not one, though somebody answers for it: it is a
     * shot, and leaves the bow and what it threw ({@link #isShot}). Taken for one, an arrow whose
     * archer had left the world was laid at the scene as explosives.
     */
    public static boolean isIndirect(@NotNull AttackDto attack) {
        return !(attack instanceof AttackerAttackDto) && !(attack instanceof AnonymousProjectileAttackDto)
                && attack.answeringAttacker().isPresent();
    }

    /** Whether an attack was a shot: fired by a player, or with no shooter known. */
    public static boolean isShot(@NotNull AttackDto attack) {
        return attack instanceof ProjectileAttackDto || attack instanceof AnonymousProjectileAttackDto;
    }

    /** Whether an indirect attack was an explosion, which is what a fight notice can say of it. */
    public static boolean isExplosion(@NotNull AttackDto attack) {
        return isIndirect(attack) && attack instanceof EntityAttackDto dealt && EXPLOSIVES.contains(dealt.entityType());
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
            // Whoever was there, and whoever answers for them: the pet and its owner both.
            if (attack instanceof AttackerAttackDto attackerAttack) {
                out.add(attackerAttack.attackerUniqueIdentifier());
            }
            attack.answeringAttacker().ifPresent(out::add);
            out.add(attack.victimUniqueIdentifier());
            out.add(attack.answeringVictim());
        }
        return out;
    }
}
