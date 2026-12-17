package com.minecraftcitiesnetwork.homelandsecurity.investigation.fight;

import com.minecraftcitiesnetwork.homelandsecurity.api.data.LocationDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.data.TimestampDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AttackerAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.FightDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.HazardAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.FightManager;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution.AttributionRule;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution.KillingBlows;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.function.ToIntFunction;

/**
 * Responsible for mapping incoming {@link AttackDto} into fights.
 * <p>
 * Routing rules:
 * <ul>
 *     <li>The victim of a fight is the first entity that receives damage for that fight.</li>
 *     <li>A hit joins an open fight only if one of the two people is already in it <em>and</em> it
 *         is happening where that fight is happening.</li>
 *     <li>If a damaged entity is not involved in any nearby existing fight, a new fight is created.</li>
 * </ul>
 *
 * <h2>Why proximity is part of the rule</h2>
 * Participation alone is transitive, and it does not decay. A brawls with B; B travels across the
 * map and is hit by C, so C joins A's fight; C then kills D, so D's murder is investigated as part
 * of A's brawl - and everyone who ever swung in it is a suspect. That is not hypothetical: it put
 * an hour of unrelated fighting two thousand blocks away into one murder case and got four
 * bystanders wanted for it. A fight still follows the people in it, because each hit only has to be
 * near the previous one, but it can no longer jump across the world on a shared name.
 */
public final class FightRouting {

    private FightRouting() {}

    /**
     * Files a hit into the fight it belongs to, from the recorder or a missed shot, which know the
     * life each player is in as the hit lands. The fight it lands in is told of a life it has not
     * seen a player in, so a hit of harm left behind is never taken as of the present life, even in a
     * fight that never held their death or a fresh one: it starts no exchange and tells nobody. There
     * is no form without it: a fight that took everybody as in their first life took an arrow a dead
     * archer loosed as of the life she came back to.
     *
     * @param limits         asked at each decision, since {@code /hs reload} swaps the config they come from
     * @param firstExchanges told when this attack is the first blow between its two players
     * @param lifeNow        the life each player is in now, or is about to come back to while dead
     */
    public static void recordDamage(
            @NotNull FightManager fightManager,
            @NotNull Supplier<FightLimits> limits,
            @NotNull AttackDto attackDto,
            @NotNull FirstExchangeObserver firstExchanges,
            @NotNull ToIntFunction<UUID> lifeNow) {
        Objects.requireNonNull(fightManager, "fightManager");
        Objects.requireNonNull(attackDto, "damageDto");
        Objects.requireNonNull(firstExchanges, "firstExchanges");

        FightLimits current = limits.get();
        UUID victimId = attackDto.victimUniqueIdentifier();

        // Looked up by everyone on either side of it: who was hit and whose side they are on, who
        // dealt it and who answers for them. A wolf's bite belongs in the fight its owner is in, and
        // a blow on somebody's wolf in theirs. Looked up under the pet alone, each opened a fight
        // of its own, and a death there could not see the owner's own blows.
        UUID answeringVictim = attackDto.answeringVictim();
        Optional<UUID> answeringAttacker = attackDto.answeringAttacker();
        UUID dealtBy = attackDto instanceof AttackerAttackDto attackerDamageDto
                ? attackerDamageDto.attackerUniqueIdentifier()
                : null;

        // The victim, then the attacker, as it always was; then whoever answers for either, where
        // that is somebody else. Each is asked once: for a player hitting a player the last two
        // are the first two again.
        Set<UUID> lookedUpBy = new LinkedHashSet<>();
        lookedUpBy.add(victimId);
        lookedUpBy.add(answeringVictim);
        if (dealtBy != null) {
            lookedUpBy.add(dealtBy);
        }
        answeringAttacker.ifPresent(lookedUpBy::add);

        Optional<FightDtoImp> open = Optional.empty();
        for (UUID participant : lookedUpBy) {
            // A hazard is the end of something the fight already holds - the landing after a launch -
            // and it lands wherever that threw them. Held to the distance limit, a long fall opened a
            // fight of its own at the bottom, holding the landing and nothing that led to it.
            open = attackDto instanceof HazardAttackDto
                    ? findOpenFightForParticipant(fightManager, current, participant)
                    : findOpenFightForParticipant(fightManager, current, participant, attackDto.location());
            if (open.isPresent()) {
                break;
            }
        }
        FightDtoImp fight = open.orElseGet(() -> FightDtoImp.start(attackDto.timestamp(), UUID.randomUUID()));
        // A life of a player's the fight has not seen them in yet is one they are in: noted before the
        // hit is read, so harm of a life that ended is known as such.
        answeringAttacker.ifPresent(attacker -> noteTheLifeNow(fight, attacker, lifeNow.applyAsInt(attacker), attackDto));
        noteTheLifeNow(fight, answeringVictim, lifeNow.applyAsInt(answeringVictim), attackDto);

        // Checked against the fight as it stood before this attack: this is the hit or shot that
        // makes the pair's exchange, not one already counted by it. A miss counts too - firing on
        // somebody starts something with them whether or not it connects, the same reasoning
        // SelfDefenceResolver applies to who struck first. It is between whoever answers on each
        // side: keyed on who was there, a wolf's first bite after its owner's punch opened the same
        // exchange twice, and lit TNT opened none.
        // Nor is a hit of a life that ended (FightDtoImp.isOfPresentLives): a burn somebody lit
        // landing after they died tells nobody of a fight they are not in, and a hit on somebody's
        // pet while they are dead leaves their next life's first exchange still to come.
        boolean ofPresentLives = fight.isOfPresentLives(attackDto);
        // Nor a blow that carries on a pet's fight into its owner's next life: the pet never left it.
        // Asked last: it reads the whole fight, and only a would-be first exchange needs it.
        boolean firstExchange = ofPresentLives
                && answeringAttacker
                .filter(attacker -> !attacker.equals(answeringVictim) && !fight.hasExchanged(attacker, answeringVictim))
                .isPresent()
                && !fight.continuesAPetsFight(attackDto, limits.get().exchangeLullMillis());

        // Add attack before adding to manager so victimId is indexed correctly
        fight.addAttack(attackDto);
        fight.addInvolvedPlayer(victimId);

        // Everyone on either side is in the fight: left out, a pet's owner was in no fight at all
        // while their wolf killed somebody, free to start a duel or change their consent.
        fight.addInvolvedPlayer(answeringVictim);
        if (dealtBy != null) {
            fight.addInvolvedPlayer(dealtBy);
        }
        answeringAttacker.ifPresent(fight::addInvolvedPlayer);

        // Always add/update the fight in the manager (this will re-index)
        fightManager.addFight(fight);

        if (firstExchange) {
            firstExchanges.onFirstExchange(attackDto, fight);
        } else if (ofPresentLives) {
            // A blow of an exchange already going, by and on the lives in it now: a bystander told of
            // it in a life that has since ended may be told again.
            firstExchanges.onBlow(attackDto, fight);
        }
    }

    public static @NotNull FightDto closeOrCreateFallbackFight(
            @NotNull FightManager fightManager, @NotNull Supplier<FightLimits> limits, @NotNull UUID victimId) {
        // Same selection as routing an attack, so the fight a death closes is the fight the killing
        // blow was just filed into. Unbounded by location deliberately: that blow put the fight
        // wherever the death is, so there is nothing to be far from.
        return liveliest(fightManager, limits.get(), fightManager.getFightsByVictim(victimId))
                .<FightDto>map(found -> {
                    found.setFightEnd(TimestampDto.now());
                    fightManager.removeFight(found);
                    return found;
                })
                .orElseGet(() -> {
                    TimestampDto now = TimestampDto.now();
                    FightDtoImp fallback = FightDtoImp.start(now, UUID.randomUUID());
                    fallback.setFightEnd(now);
                    return fallback;
                });
    }

    private static void noteTheLifeNow(@NotNull FightDtoImp fight, @NotNull UUID player, int life, @NotNull AttackDto attack) {
        if (life > fight.presentLifeOf(player).orElse(0)) {
            fight.lifeEnded(player, life - 1, attack.timestamp().toEpochMilliUtc());
        }
    }

    /**
     * Leaves everybody else in the fight a death has just closed in a fight of their own, as it
     * stood. After the killing blow is stamped: see {@link FightDtoImp#carriedOnAfter}.
     *
     * @param rule whether a told bystander may still defend the deceased once they are dead
     */
    public static void carryOn(@NotNull FightManager fightManager, @NotNull FightDto closed, @NotNull UUID deceased,
                               @NotNull AttributionRule rule) {
        if (closed instanceof FightDtoImp fight) {
            fight.carriedOnAfter(deceased, rule.defendOthers() && rule.stepInGraceMs() > 0L).ifPresent(fightManager::addFight);
        }
    }

    /**
     * Marks a death that opens no case in the fight it happened in, which goes on: the killing blow
     * is stamped, so the rules read the player's next death from after this one, and the player
     * starts afresh with everybody, as after a death that opens a case ({@link FightDtoImp#forget}).
     * The fight goes on without the hits nobody can read any more, as one a case took does
     * ({@link FightDtoImp#goneOnAfterADeathThatOpensNoCase}).
     *
     * @param rule   how recent a hit has to be to have been part of the death
     * @param diedAt when they died, on the clock the hits were stamped with
     */
    public static void afterDeathThatOpensNoCase(
            @NotNull FightManager fightManager,
            @NotNull Supplier<FightLimits> limits,
            @NotNull UUID deceased,
            @NotNull AttributionRule rule,
            @NotNull TimestampDto diedAt) {
        findOpenFightForParticipant(fightManager, limits, deceased).ifPresent(open -> {
            KillingBlows.stamp(open, deceased, rule, diedAt);
            fightManager.removeFight(open);
            fightManager.addFight(open.goneOnAfterADeathThatOpensNoCase(deceased));
        });
    }

    /**
     * The fight this participant is presently in, wherever it is being fought. For asking whether
     * somebody is in combat at all; routing an attack uses the location-bounded overload.
     */
    public static @NotNull Optional<FightDtoImp> findOpenFightForParticipant(
            @NotNull FightManager fightManager, @NotNull Supplier<FightLimits> limits, @NotNull UUID participant) {
        return findOpenFightForParticipant(fightManager, limits.get(), participant);
    }

    private static @NotNull Optional<FightDtoImp> findOpenFightForParticipant(
            @NotNull FightManager fightManager, @NotNull FightLimits limits, @NotNull UUID participant) {
        return liveliest(fightManager, limits, candidatesFor(fightManager, participant));
    }

    /**
     * The fight this participant is presently in, provided it is being fought within range of
     * {@code near}.
     */
    public static @NotNull Optional<FightDtoImp> findOpenFightForParticipant(
            @NotNull FightManager fightManager,
            @NotNull Supplier<FightLimits> limits,
            @NotNull UUID participant,
            @NotNull LocationDto near) {
        return findOpenFightForParticipant(fightManager, limits.get(), participant, near);
    }

    private static @NotNull Optional<FightDtoImp> findOpenFightForParticipant(
            @NotNull FightManager fightManager,
            @NotNull FightLimits limits,
            @NotNull UUID participant,
            @NotNull LocationDto near) {
        return liveliest(fightManager, limits, candidatesFor(fightManager, participant),
                fight -> isWithinRange(limits, fight, near));
    }

    private static @NotNull Set<FightDto> candidatesFor(@NotNull FightManager fightManager, @NotNull UUID participant) {
        Set<FightDto> candidates = new LinkedHashSet<>(fightManager.getFightsByVictim(participant));
        candidates.addAll(fightManager.getFightsByAttacker(participant));

        for (FightDto fightDto : fightManager.fights()) {
            if (fightDto.involvedPlayers().contains(participant)) {
                candidates.add(fightDto);
            }
        }
        return candidates;
    }

    /** As the bounded {@link #liveliest(FightManager, FightLimits, Collection, Predicate)}, wherever the fight is. */
    private static @NotNull Optional<FightDtoImp> liveliest(
            @NotNull FightManager fightManager, @NotNull FightLimits limits, @NotNull Collection<FightDto> candidates) {
        return liveliest(fightManager, limits, candidates, _ -> true);
    }

    /**
     * Picks the fight with the most recent hit among the candidates, evicting the ones that have
     * gone quiet for longer than the configured window.
     * <p>
     * The eviction is the point, not housekeeping: a fight only ever leaves the manager when one of
     * its participants dies, so one that ended with everybody alive stays open forever. Every later
     * attack by anyone who was in it - including damage they take from a fall or a mob, which is
     * recorded as a fight too - is then routed into that same stale fight, and the murder that
     * eventually happens is filed under whoever was hit first in it, hours earlier.
     * <p>
     * A candidate out of range is skipped rather than evicted: it is a live fight somewhere else,
     * and this attack simply is not part of it.
     */
    private static @NotNull Optional<FightDtoImp> liveliest(
            @NotNull FightManager fightManager,
            @NotNull FightLimits limits,
            @NotNull Collection<FightDto> candidates,
            @NotNull Predicate<FightDtoImp> inRange) {
        long now = System.currentTimeMillis();
        long window = limits.inactivityWindowMillis();

        FightDtoImp liveliest = null;
        long liveliestActivity = Long.MIN_VALUE;

        for (FightDto candidate : candidates) {
            if (!(candidate instanceof FightDtoImp imp)) {
                continue;
            }

            long lastActivity = lastActivityMillis(imp);
            if (now - lastActivity > window) {
                fightManager.removeFight(imp);
                continue;
            }

            if (!inRange.test(imp)) {
                continue;
            }

            if (lastActivity > liveliestActivity) {
                liveliest = imp;
                liveliestActivity = lastActivity;
            }
        }

        return Optional.ofNullable(liveliest);
    }

    /**
     * Whether a fight is close enough to an incoming attack to be the same fight.
     * <p>
     * Measured from the fight's most recent hit rather than from where it started, so a running
     * battle stays one fight for as long as it keeps moving in steps: each hit only has to be near
     * the one before it. A fight that has not landed a hit yet has no place to be far from, and is
     * always in range.
     */
    private static boolean isWithinRange(
            @NotNull FightLimits limits, @NotNull FightDtoImp fight, @NotNull LocationDto near) {
        return fight.lastAttackLocation().map(last -> isWithinRange(limits, last, near)).orElse(true);
    }

    private static boolean isWithinRange(
            @NotNull FightLimits limits, @NotNull LocationDto last, @NotNull LocationDto near) {
        // Never the same fight across a world border, whatever the radius is set to.
        if (!last.world().equals(near.world())) {
            return false;
        }

        double maxDistance = limits.maxJoinDistanceBlocks();
        if (maxDistance <= 0) {
            return true;
        }

        double dx = last.x() - near.x();
        double dy = last.y() - near.y();
        double dz = last.z() - near.z();

        return (dx * dx) + (dy * dy) + (dz * dz) <= maxDistance * maxDistance;
    }

    /**
     * When this fight last saw a hit, from the fight's own wall-clock stamp.
     * <p>
     * Deliberately not derived from the attack timestamps: {@code TimestampDto} captures local
     * wall-clock fields and {@code toEpochMilliUtc} reads them as UTC, so on a non-UTC server that
     * epoch is off by the zone offset. Comparing it against {@code System.currentTimeMillis()} made
     * every fight look hours idle, so each hit evicted the previous fight and every murder resolved
     * to an empty fallback - the weapon evidence vanished. One clock stamps, the same clock reads.
     */
    private static long lastActivityMillis(@NotNull FightDtoImp fight) {
        return fight.lastActivityAtEpochMs();
    }
}
