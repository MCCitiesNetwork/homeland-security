package com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution;

import com.minecraftcitiesnetwork.homelandsecurity.api.data.LocationDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.data.TimestampDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.Lawfulness;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AttackerAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.FightDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.StepInNotice;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.LethalAttacks;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.RecordedAttack;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.WeaponAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.FightDtoImp;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.HitLives;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.Openers;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.PetFights;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.IntStream;

/**
 * Determines whether a killing was defence - of the killer themselves, or of somebody the deceased
 * was attacking - based on recorded fight data.
 * <p>
 * A fight recorded with lives (every hit since V12 says which life of each side it is of,
 * {@link AttackDto#attackerLife} and {@link AttackDto#victimSideLife}) is judged by those numbers:
 * two hits are of the same life of a player when the numbers are equal, and nothing is counted from
 * where deaths sit in the fight. A fight stored before that is judged as it always was, cut where the
 * deceased last died. Which of the two a judgement is, is read off one hit: the killing blow for a
 * death, the opening blow for {@link #mayStepIn}.
 */
public final class SelfDefenceResolver {

    /**
     * Where a walk back through a fight stops when nothing cuts it: before index 0, so it reads every
     * hit.
     */
    private static final int BEFORE_THE_FIRST_HIT = -1;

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

        // Killed by a fall, a fire, a mob: nobody defended themselves.
        return killingOf(fight, deceasedUniqueIdentifier)
                .flatMap(killing -> CaseAttribution.answerableFor(killing.attacks().get(killing.killingBlow()))
                        .map(killer -> wasDefending(killing, killer, rule)))
                .orElse(false);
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
     * Stepping in counts only for a player who was told they may: the notice goes to the players
     * near the opening blow, and is kept with the fight ({@link StepInNotice}). And then only under
     * two conditions. The deceased must have started the exchange with the person being defended:
     * somebody hitting back at their own attacker is defending themselves, and joining in against
     * them is joining the attack. And that exchange must still have been going when the
     * participant's first blow landed - no lull longer than the window between the deceased's last
     * blow on that person and the participant stepping in.
     * <p>
     * In a fight recorded with lives, the participant is judged in every life of theirs that is in an
     * exchange with the deceased's life that ended, and is cleared only if they were defending in
     * each. Somebody who opened on the deceased in one life and was attacked by them in the next
     * started it: what they did before they died is not wiped out by dying.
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

        return killingOf(fight, deceasedUniqueIdentifier)
                .map(killing -> wasDefending(killing, participantUniqueIdentifier, rule))
                .orElse(false);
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
     * No, too, for somebody in an exchange of their own with the attacker's target that is still
     * going. They were told they could defend the player they were hitting.
     * <p>
     * In a fight recorded with lives, telling is the judgement asked in advance: suppose the
     * bystander were told now, in the life they are in, and struck the attacker dead at once, with a
     * hit of the life the opening blow is of; would {@link #wasDefending} clear them? It is asked
     * through the same code the judgement runs, on the fight with that notice and that blow added,
     * so the two cannot say different things. The bystander's life is the life the fight shows them
     * in ({@link HitLives#present}); a live fight holds every death of the players in it, so that is
     * the life they are in.
     * <p>
     * The attacker stands in the deceased's place, because that is who they would be if the
     * bystander killed them. The victim is the one the notice is about, given by the caller that
     * records the notice, so the rule and the notice name the same person.
     */
    public static boolean mayStepIn(
            @NotNull FightDto fight,
            @NotNull UUID attackerUniqueIdentifier,
            @NotNull UUID victimUniqueIdentifier,
            @NotNull UUID bystanderUniqueIdentifier,
            @NotNull AttributionRule rule
    ) {
        return mayStepIn(fight, attackerUniqueIdentifier, victimUniqueIdentifier, bystanderUniqueIdentifier,
                attacks -> presentLife(fight, attacks, bystanderUniqueIdentifier), rule);
    }

    /**
     * Whether the player an opening blow landed on may be told they may defend themselves: in a
     * fight recorded with lives, whether their striking the attacker dead now, in the life they are
     * in, would be judged as defending themselves ({@link #wasDefending}), asked through the same
     * code the judgement runs. An exchange of theirs with the attacker that they opened, in a life
     * that has ended, and is still going, is not undone by this one. A fight stored before lives were
     * kept is told so, as it always was.
     *
     * @param attackerUniqueIdentifier who dealt the opening blow, the last attack in the fight: the
     *                                 player, or the pet that bit
     */
    public static boolean mayDefendThemselves(
            @NotNull FightDto fight,
            @NotNull UUID attackerUniqueIdentifier,
            @NotNull AttributionRule rule
    ) {
        Objects.requireNonNull(fight, "fight");
        Objects.requireNonNull(attackerUniqueIdentifier, "attackerUniqueIdentifier");
        Objects.requireNonNull(rule, "rule");
        List<AttackDto> attacks = List.copyOf(fight.attacks());
        if (attacks.isEmpty() || !HitLives.isRecorded(attacks.getLast())) {
            return true;
        }
        AttackDto opening = attacks.getLast();
        if (!ofTheLivesBeingLived(fight, attacks, opening)) {
            return false;
        }
        UUID victim = opening.answeringVictim();
        int victimLife = opening.victimSideLife().getAsInt();
        List<AttackDto> supposed = withSupposedKilling(attacks, opening, attackerUniqueIdentifier, victim, victimLife);
        return killingOf(supposed, fight.stepInNotices(), attackerUniqueIdentifier)
                .map(killing -> wasDefending(killing, victim, rule))
                .orElse(false);
    }

    /**
     * Whom the opening blow, the last attack in the fight, stepped in to defend: somebody its target
     * had struck first, whom its dealer was told they may defend, as {@link #wasDefending} would judge
     * it were the target struck dead now. Empty for a blow that defended nobody, and for a fight stored
     * before lives were kept, which is never a fight being fought.
     */
    public static @NotNull Optional<UUID> defendedByOpening(@NotNull FightDto fight, @NotNull AttributionRule rule) {
        Objects.requireNonNull(fight, "fight");
        Objects.requireNonNull(rule, "rule");
        List<AttackDto> attacks = List.copyOf(fight.attacks());
        if (!rule.defendOthers() || attacks.isEmpty() || !HitLives.isRecorded(attacks.getLast())) {
            return Optional.empty();
        }
        int at = attacks.size() - 1;
        AttackDto opening = attacks.get(at);
        Optional<UUID> dealer = opening.answeringAttacker();
        if (dealer.isEmpty()) {
            return Optional.empty();
        }
        // Who was struck, as a notice names an attacker: the pet itself, which has no life of its own.
        UUID struckThere = opening.victimUniqueIdentifier();
        Party struck = Party.of(struckThere, HitLives.of(opening, struckThere));
        Party stepper = Party.of(dealer.get(), opening.attackerLife());
        Killing asIfKilled = new Killing(attacks, struck, at, BEFORE_THE_FIRST_HIT, fight.stepInNotices(), true, Openers.of(attacks));
        return defendedFrom(asIfKilled, struck, stepper, at, rule).map(Party::player);
    }

    /**
     * Whether a told bystander may still step in, and until when: a first blow of theirs on the
     * attacker now would be judged as defending ({@link #wasDefending}), asked through the same code
     * the judgement runs, on the fight with that blow added. Empty when it would not: the attack is
     * over, the grace after the killing has run out, or they are no longer in the lives the notice
     * names.
     * <p>
     * Until the end of the exchange: a window after the last blow between the attacker and the
     * defended, or the grace after the attacker killed them.
     *
     * @param bystanderLife the life the bystander is in, as the server knows it
     * @param now           as a hit's time is kept: local wall-clock time read as UTC
     */
    public static @NotNull Optional<StepInWindow> stepInWindow(@NotNull FightDto fight, @NotNull StepInNotice notice, int bystanderLife,
                                                               long now, @NotNull AttributionRule rule) {
        Objects.requireNonNull(fight, "fight");
        Objects.requireNonNull(notice, "notice");
        Objects.requireNonNull(rule, "rule");
        List<AttackDto> attacks = List.copyOf(fight.attacks());
        if (!rule.defendOthers() || rule.windowMs() <= 0L || attacks.isEmpty() || notice.lives().isEmpty()) {
            return Optional.empty();
        }
        StepInNotice.Lives lives = notice.lives().get();
        UUID attacker = notice.attacker();
        // A notice of a pet's attack names the pet, and the life it names is its owner's.
        UUID attackersSide = sideOf(attacks, attacker);
        if (lives.bystanderLife() != bystanderLife
                || !presentLife(fight, attacks, attackersSide).equals(OptionalInt.of(lives.attackerLife()))) {
            return Optional.empty();
        }
        // When it would end is a pass or two over the hits; whether a blow now would be defence is the
        // whole judgement. A bar asks once a second for every notice a live fight still holds, most of
        // them long run out, so the end is asked first.
        Party from = attackersSide.equals(attacker) ? Party.of(attacker, OptionalInt.of(lives.attackerLife())) : Party.anyLife(attacker);
        Party defended = Party.of(notice.victim(), OptionalInt.of(lives.victimLife()));
        Optional<AttackDto> died = endingBlow(attacks, defended, attacks.size());
        OptionalLong lastBlow = lastBetween(attacks, from, defended);
        if (died.isEmpty() && lastBlow.isEmpty()) {
            return Optional.empty();
        }
        long until = died.isPresent()
                ? died.get().timestamp().toEpochMilliUtc() + rule.stepInGraceMs()
                : lastBlow.getAsLong() + rule.windowMs();
        if (until <= now) {
            return Optional.empty();
        }
        List<AttackDto> supposed = withSupposedBlow(attacks, TimestampDto.of(now), attacks.getLast().location(),
                notice.bystander(), bystanderLife, attacker, attackersSide, lives.attackerLife());
        boolean wouldDefend = killingOf(supposed, fight.stepInNotices(), attacker)
                .map(killing -> wasDefending(killing, notice.bystander(), rule))
                .orElse(false);
        return wouldDefend ? Optional.of(new StepInWindow(attacker, notice.victim(), until, died.isPresent())) : Optional.empty();
    }

    /** Who answers for what this one deals: its owner, for a pet; themselves, for anybody else. */
    private static @NotNull UUID sideOf(@NotNull List<AttackDto> attacks, @NotNull UUID dealer) {
        return attacks.stream()
                .filter(attack -> dealtBy(attack, dealer))
                .map(AttackDto::answeringAttacker)
                .flatMap(Optional::stream)
                .findFirst()
                .orElse(dealer);
    }

    /** When the last hit between these two parties, either way, landed. */
    private static @NotNull OptionalLong lastBetween(@NotNull List<AttackDto> attacks, @NotNull Party one, @NotNull Party other) {
        Openers openers = Openers.of(attacks);
        for (int index = attacks.size() - 1; index >= 0; index--) {
            AttackDto attack = attacks.get(index);
            if (isBetween(attack, one.player(), other.player(), openers) && one.isOn(attack) && other.isOn(attack)) {
                return OptionalLong.of(attack.timestamp().toEpochMilliUtc());
            }
        }
        return OptionalLong.empty();
    }

    /**
     * Whether a recorded blow is of the life each of its sides is in, as the fight shows them: not
     * harm left behind by somebody who has died, not a blow on a pet whose owner is dead.
     */
    private static boolean ofTheLivesBeingLived(@NotNull FightDto fight, @NotNull List<AttackDto> attacks, @NotNull AttackDto blow) {
        boolean attackers = blow.answeringAttacker()
                .map(attacker -> presentLife(fight, attacks, attacker).equals(blow.attackerLife()))
                .orElse(false);
        return attackers && presentLife(fight, attacks, blow.answeringVictim()).equals(blow.victimSideLife());
    }

    /**
     * The life a player is in: the one a live fight holds, told of every death of theirs, or for a
     * fight read back, the one its hits show ({@link HitLives#present}).
     */
    private static @NotNull OptionalInt presentLife(@NotNull FightDto fight, @NotNull List<AttackDto> attacks, @NotNull UUID player) {
        OptionalInt held = fight instanceof FightDtoImp live ? live.presentLifeOf(player) : OptionalInt.empty();
        return held.isPresent() ? held : HitLives.present(attacks, player);
    }

    /**
     * The hits with one more: the player named striking the attacker of the opening blow dead at
     * once, in the life given, on the attacker's life the opening blow is of. A blow nobody dealt,
     * only supposed, to ask the judgement in advance.
     */
    private static @NotNull List<AttackDto> withSupposedKilling(@NotNull List<AttackDto> attacks, @NotNull AttackDto opening,
                                                                @NotNull UUID attacker, @NotNull UUID striker, int strikerLife) {
        return withSupposedBlow(attacks, opening.timestamp(), opening.location(), striker, strikerLife,
                attacker, opening.answeringAttacker().orElse(attacker), opening.attackerLife().getAsInt());
    }

    /**
     * The hits with one more: the striker, in the life given, striking the target dead at the time
     * given, on the target's side in the life given. A blow nobody dealt, only supposed.
     */
    private static @NotNull List<AttackDto> withSupposedBlow(@NotNull List<AttackDto> attacks, @NotNull TimestampDto at,
                                                             @NotNull LocationDto where, @NotNull UUID striker, int strikerLife,
                                                             @NotNull UUID target, @NotNull UUID targetSide, int targetLife) {
        WeaponAttackDto blow = WeaponAttackDto.of(at, striker, target, where, true, 20.0D, true, new byte[0]);
        ((RecordedAttack) blow).answers(striker, targetSide, Lawfulness.CRIME);
        ((RecordedAttack) blow).inLives(strikerLife, targetLife);
        List<AttackDto> supposed = new ArrayList<>(attacks.size() + 1);
        supposed.addAll(attacks);
        supposed.add(blow);
        return supposed;
    }

    /**
     * As {@link #mayStepIn(FightDto, UUID, UUID, UUID, AttributionRule)}, with the life the bystander is in
     * as the server knows it - a death the fight does not hold included - for a fight being fought.
     */
    public static boolean mayStepIn(
            @NotNull FightDto fight,
            @NotNull UUID attackerUniqueIdentifier,
            @NotNull UUID victimUniqueIdentifier,
            @NotNull UUID bystanderUniqueIdentifier,
            int bystanderLife,
            @NotNull AttributionRule rule
    ) {
        return mayStepIn(fight, attackerUniqueIdentifier, victimUniqueIdentifier, bystanderUniqueIdentifier,
                _ -> OptionalInt.of(bystanderLife), rule);
    }

    private static boolean mayStepIn(
            @NotNull FightDto fight,
            @NotNull UUID attackerUniqueIdentifier,
            @NotNull UUID victimUniqueIdentifier,
            @NotNull UUID bystanderUniqueIdentifier,
            @NotNull Function<List<AttackDto>, OptionalInt> bystanderLife,
            @NotNull AttributionRule rule
    ) {
        Objects.requireNonNull(fight, "fight");
        Objects.requireNonNull(attackerUniqueIdentifier, "attackerUniqueIdentifier");
        Objects.requireNonNull(victimUniqueIdentifier, "victimUniqueIdentifier");
        Objects.requireNonNull(bystanderUniqueIdentifier, "bystanderUniqueIdentifier");
        Objects.requireNonNull(rule, "rule");

        // Nobody is promised what the rule would not keep.
        if (!rule.defendOthers()) {
            return false;
        }

        List<AttackDto> attacks = List.copyOf(fight.attacks());
        if (attacks.isEmpty()) {
            return false;
        }

        int openingBlow = attacks.size() - 1;
        AttackDto opening = attacks.get(openingBlow);
        Openers openers = Openers.of(attacks);
        if (!HitLives.isRecorded(opening)) {
            // As it always was: from where the attacker, and then the victim, last died.
            int attackersLastDeath = lastDeathOf(attacks, attackerUniqueIdentifier, attacks.size());
            if (exchange(attacks, attackersLastDeath, openingBlow, Party.anyLife(attackerUniqueIdentifier),
                    Party.anyLife(bystanderUniqueIdentifier), rule, openers).isPresent()) {
                return false;
            }
            int victimsLastDeath = lastDeathOf(attacks, victimUniqueIdentifier, attacks.size());
            return exchange(attacks, victimsLastDeath, openingBlow, Party.anyLife(victimUniqueIdentifier),
                    Party.anyLife(bystanderUniqueIdentifier), rule, openers).isEmpty();
        }

        // Harm somebody left behind when they died tells nobody: there is nobody in that life to strike.
        if (!ofTheLivesBeingLived(fight, attacks, opening)) {
            return false;
        }
        // Nobody trading blows with the attacker or with the one they would defend, in the lives they
        // are in: they were told they could defend the player they were hitting. Then the judgement
        // asked in advance on top, so a telling is only ever fewer than either.
        Party bystander = Party.of(bystanderUniqueIdentifier, bystanderLife.apply(attacks));
        Party attacker = Party.of(attackerUniqueIdentifier, HitLives.of(opening, attackerUniqueIdentifier));
        Party struck = Party.of(victimUniqueIdentifier, opening.victimSideLife());
        if (exchange(attacks, BEFORE_THE_FIRST_HIT, openingBlow, attacker, bystander, rule, openers).isPresent()
                || exchange(attacks, BEFORE_THE_FIRST_HIT, openingBlow, struck, bystander, rule, openers).isPresent()) {
            return false;
        }
        // The judgement asked in advance: told now, in the life they are in, they strike the attacker
        // dead at that moment. Cleared, they may be told; not cleared, the notice would promise what the rule
        // does not keep.
        int life = bystanderLife.apply(attacks).orElse(0);
        List<AttackDto> supposed = withSupposedKilling(attacks, opening, attackerUniqueIdentifier, bystanderUniqueIdentifier, life);
        List<StepInNotice> told = new ArrayList<>(fight.stepInNotices());
        told.add(new StepInNotice(attackerUniqueIdentifier, victimUniqueIdentifier, bystanderUniqueIdentifier, opening.timestamp().toEpochMilliUtc(),
                Optional.of(new StepInNotice.Lives(opening.attackerLife().getAsInt(), opening.victimSideLife().getAsInt(), life))));
        return killingOf(supposed, told, attackerUniqueIdentifier)
                .map(killing -> wasDefending(killing, bystanderUniqueIdentifier, rule))
                .orElse(false);
    }

    /**
     * The killing being judged, or empty when nothing in the fight killed the deceased.
     * <p>
     * A fight outlives a death that opened no case - a consented duel, a death in a world that makes
     * no cases - so the killing being judged is the last one.
     */
    private static @NotNull Optional<Killing> killingOf(@NotNull FightDto fight, @NotNull UUID deceasedUniqueIdentifier) {
        Objects.requireNonNull(fight, "fight");
        return killingOf(List.copyOf(fight.attacks()), fight.stepInNotices(), deceasedUniqueIdentifier);
    }

    private static @NotNull Optional<Killing> killingOf(@NotNull List<AttackDto> attacks, @NotNull Collection<StepInNotice> notices,
                                                        @NotNull UUID deceasedUniqueIdentifier) {
        Objects.requireNonNull(deceasedUniqueIdentifier, "deceasedUniqueIdentifier");

        OptionalInt killingBlow = LethalAttacks.lastLethalIndexOn(attacks, deceasedUniqueIdentifier, attacks.size());
        if (killingBlow.isEmpty()) {
            return Optional.empty();
        }

        int previousDeath = lastDeathOf(attacks, deceasedUniqueIdentifier, killingBlow.getAsInt());
        AttackDto blow = attacks.get(killingBlow.getAsInt());
        // The deceased's life is their side's life on the blow that killed them. A pet's is none of
        // its owner's: a pet dies once, and is judged on its own blows.
        Party deceased = Party.of(deceasedUniqueIdentifier, HitLives.of(blow, deceasedUniqueIdentifier));
        return Optional.of(new Killing(attacks, deceased, killingBlow.getAsInt(), previousDeath, notices,
                HitLives.isRecorded(blow), Openers.of(attacks)));
    }

    private static boolean wasDefending(
            @NotNull Killing killing,
            @NotNull UUID participantUniqueIdentifier,
            @NotNull AttributionRule rule
    ) {
        if (!killing.livesRecorded()) {
            return wasDefendingAsBeforeLives(killing, participantUniqueIdentifier, rule);
        }
        // The deceased in the life that ended, with the lives before it their pet's fight with the
        // participant carried on into it.
        Party deceased = joinedWith(killing.attacks(), killing.killingBlow(), killing.deceased(), participantUniqueIdentifier, rule,
                killing.openers());
        boolean inAnExchange = false;
        for (Party participant : livesOfTheParticipant(killing, deceased, participantUniqueIdentifier, rule)) {
            Optional<Exchange> exchange = exchange(killing.attacks(), BEFORE_THE_FIRST_HIT, killing.killingBlow(),
                    deceased, participant, rule, killing.openers());
            if (exchange.isEmpty()) {
                continue; // that exchange with them was over before they died
            }
            inAnExchange = true;
            if (!wasDefending(killing, deceased, exchange.get(), participant, rule)) {
                return false;
            }
        }
        return inAnExchange;
    }

    /**
     * Every life of the participant that traded a hit or a shot with the deceased's life that ended,
     * on whichever side of it they are, in groups: lives their pet's fight with the deceased carried
     * on from one into the next are one group, judged as one exchange.
     */
    private static @NotNull List<Party> livesOfTheParticipant(@NotNull Killing killing, @NotNull Party deceased,
                                                              @NotNull UUID participant, @NotNull AttributionRule rule) {
        List<Integer> lives = IntStream.rangeClosed(0, killing.killingBlow())
                .mapToObj(index -> killing.attacks().get(index))
                .filter(attack -> isBetween(attack, deceased.player(), participant, killing.openers()) && deceased.isOn(attack))
                .map(attack -> HitLives.of(attack, participant))
                .filter(OptionalInt::isPresent)
                .mapToInt(OptionalInt::getAsInt)
                .distinct()
                .sorted()
                .boxed()
                .toList();
        List<Party> groups = new ArrayList<>();
        TreeSet<Integer> group = new TreeSet<>();
        for (int life : lives) {
            boolean carriedOn = !group.isEmpty()
                    && PetFights.carriedInto(killing.attacks(), killing.killingBlow(), participant, group.last(), deceased.player(),
                            rule.windowMs(), killing.openers()).equals(OptionalInt.of(life));
            if (!group.isEmpty() && !carriedOn) {
                groups.add(new Party(participant, Optional.of(Set.copyOf(group))));
                group = new TreeSet<>();
            }
            group.add(life);
        }
        if (!group.isEmpty()) {
            groups.add(new Party(participant, Optional.of(Set.copyOf(group))));
        }
        return groups;
    }

    /**
     * A party with every life their pet's fight with the other carried them on through: a pet does
     * not die with its owner, so where its fight with the other was still going when its owner came
     * back to it, the life they came back to carries that exchange on, and the two are one. Back from
     * the party's life and on from it, as far as it goes. A party of no life is left as it is.
     */
    private static @NotNull Party joinedWith(@NotNull List<AttackDto> attacks, int upTo, @NotNull Party party,
                                             @NotNull UUID other, @NotNull AttributionRule rule, @NotNull Openers openers) {
        if (party.lives().isEmpty() || party.lives().get().size() != 1) {
            return party;
        }
        UUID owner = party.player();
        int life = party.lives().get().iterator().next();
        Set<Integer> lives = new TreeSet<>(Set.of(life));
        List<Integer> earlierLives = PetFights.livesOfThePetsFight(attacks, upTo, owner, other, openers)
                .filter(earlier -> earlier < life).boxed().sorted(Comparator.reverseOrder()).toList();
        int reached = life;
        for (int earlier : earlierLives) {
            if (!PetFights.carriedInto(attacks, upTo, owner, earlier, other, rule.windowMs(), openers).equals(OptionalInt.of(reached))) {
                break;
            }
            lives.add(earlier);
            reached = earlier;
        }
        OptionalInt later = PetFights.carriedInto(attacks, upTo, owner, life, other, rule.windowMs(), openers);
        while (later.isPresent()) {
            lives.add(later.getAsInt());
            later = PetFights.carriedInto(attacks, upTo, owner, later.getAsInt(), other, rule.windowMs(), openers);
        }
        return new Party(owner, Optional.of(Set.copyOf(lives)));
    }

    /**
     * Whether the participant, in one life, was defending: the deceased struck first in their
     * exchange, or they stepped in for somebody the deceased was attacking.
     * <p>
     * The deceased striking first clears nobody when that first blow was itself a step-in against the
     * participant: a bystander who was told they may defend somebody the participant had struck
     * first. Read as an opening blow like any other, the attacker who killed whoever stepped in to
     * stop them was cleared as defending themselves.
     */
    private static boolean wasDefending(
            @NotNull Killing killing,
            @NotNull Party deceased,
            @NotNull Exchange withParticipant,
            @NotNull Party participant,
            @NotNull AttributionRule rule
    ) {
        if (!rule.defendOthers()) {
            // The server does not count stepping in for somebody else as defence, so a step-in is an
            // opening blow like any other.
            return withParticipant.deceasedStruckFirst();
        }
        if (withParticipant.deceasedStruckFirst()) {
            return defendedFrom(killing, participant, deceased, withParticipant.firstBlow(), rule).isEmpty();
        }
        // The participant struck first, so the only defence left is of somebody else: somebody the
        // deceased had already started on, in an exchange still going when the participant stepped in.
        return defendedFrom(killing, deceased, participant, withParticipant.firstBlow(), rule).isPresent();
    }

    /**
     * Whom the stepper's first blow on {@code against}, at {@code steppedIn}, defended: somebody
     * {@code against} had struck first, in an exchange still going when the stepper stepped in, whom
     * the stepper was told they may defend and was not trading blows with. Empty for a blow that
     * defended nobody.
     * <p>
     * Still going takes in a short grace after {@code against} killed them: see {@link #stillToDefend}.
     * And struck first means opened on: a first blow that was itself a step-in against the defended
     * opened nothing, so somebody who stepped in for the attacker defended nobody. That is asked of
     * an earlier blow each time, so it ends.
     */
    private static @NotNull Optional<Party> defendedFrom(@NotNull Killing killing, @NotNull Party against, @NotNull Party stepper,
                                                         int steppedIn, @NotNull AttributionRule rule) {
        // Asked of most blows, and almost never so: nothing is read off the hits unless somebody told
        // this stepper of an attack by this one.
        if (!killing.toldOf(against.player(), stepper.player())) {
            return Optional.empty();
        }
        List<AttackDto> attacks = killing.attacks();
        for (Party struck : struckBy(killing, against, steppedIn, stepper.player())) {
            // With the lives their pet's fight with the one they were defended from carried them on through.
            Party defended = joinedWith(attacks, killing.killingBlow(), struck, against.player(), rule, killing.openers());
            // Only somebody who was told, in this life of theirs, about this life of the defended
            // being attacked by this life of the other. The notice goes to the players near the
            // opening blow, and one who was not there to be told was not defending anybody: they
            // joined a fight. A notice that says nothing of lives proves nothing here.
            if (!killing.toldIn(against, defended, stepper)) {
                continue;
            }
            // Not somebody already dead, but for a short grace after the other killed them.
            if (!stillToDefend(attacks, defended, against, steppedIn, rule, killing.openers())) {
                continue;
            }
            // Nor somebody who was trading blows with the one they claim to have defended. Nobody
            // like that is told any more, but a fight stored before that was fixed can still hold
            // such a notice, and the rule has to hold without leaning on who was told.
            if (exchange(attacks, BEFORE_THE_FIRST_HIT, steppedIn, defended, stepper, rule, killing.openers()).isPresent()) {
                continue;
            }
            Optional<Exchange> withDefended = exchange(attacks, BEFORE_THE_FIRST_HIT, steppedIn, against, defended, rule, killing.openers());
            if (withDefended.isPresent() && withDefended.get().deceasedStruckFirst()
                    && defendedFrom(killing, defended, against, withDefended.get().firstBlow(), rule).isEmpty()) {
                return Optional.of(defended);
            }
        }
        return Optional.empty();
    }

    /**
     * Everyone this party struck or fired on before this blow, other than the one named, each in the
     * life it landed on: that is the life somebody stepping in defended.
     */
    private static @NotNull Set<Party> struckBy(@NotNull Killing killing, @NotNull Party by, int before, @NotNull UUID other) {
        Set<Party> struck = new LinkedHashSet<>();
        for (int index = 0; index < before; index++) {
            AttackDto attack = killing.attacks().get(index);
            UUID struckSide = attack.answeringVictim();
            if (byTheDeceased(attack, by.player(), killing.openers()) && by.isOn(attack)
                    && !onTheDeceased(attack, by.player())
                    && !struckSide.equals(other)) {
                struck.add(Party.of(struckSide, HitLives.of(attack, struckSide)));
            }
        }
        return struck;
    }

    /**
     * Whether the defended was still somebody to defend at {@code before}: the latest of their lives
     * not ended by a blow before it, or ended by a crime of the one they were defended from, no longer
     * than the grace before it. A life their pet's fight carried on into the next is not over.
     * <p>
     * The grace is there because the offer to step in otherwise ended the instant the person defended
     * died, often before anybody told could reach the attacker. It is judged at the first blow, like
     * every step-in: a burn begun in time that kills later is in time.
     */
    private static boolean stillToDefend(@NotNull List<AttackDto> attacks, @NotNull Party defended, @NotNull Party from, int before,
                                         @NotNull AttributionRule rule, @NotNull Openers openers) {
        return endingBlow(attacks, defended, before)
                .map(ended -> rule.stepInGraceMs() > 0L
                        && ended.lawfulness() == Lawfulness.CRIME
                        && byTheDeceased(ended, from.player(), openers) && from.isOn(ended)
                        && attacks.get(before).timestamp().toEpochMilliUtc() - ended.timestamp().toEpochMilliUtc() <= rule.stepInGraceMs())
                .orElse(true);
    }

    /** The blow before {@code before} that ended the latest of the party's lives, if one did. */
    private static @NotNull Optional<AttackDto> endingBlow(@NotNull List<AttackDto> attacks, @NotNull Party party, int before) {
        OptionalInt latest = party.latest();
        return IntStream.range(0, before)
                .mapToObj(attacks::get)
                .filter(attack -> attack.wasLethal() && attack.wasHit()
                        && party.player().equals(attack.victimUniqueIdentifier())
                        && (latest.isEmpty() || HitLives.of(attack, party.player()).orElse(-1) == latest.getAsInt()))
                .findFirst();
    }

    /**
     * A fight stored before lives were kept, judged as it always was: the participant's exchange is
     * cut only where the deceased last died, and the defended's where the defended last died. The
     * order of old rows around a death inside a second or two is not reliable, and a killer's own
     * death stamped a second before his blow made him the one who struck first.
     */
    private static boolean wasDefendingAsBeforeLives(
            @NotNull Killing killing,
            @NotNull UUID participantUniqueIdentifier,
            @NotNull AttributionRule rule
    ) {
        List<AttackDto> attacks = killing.attacks();
        UUID deceased = killing.deceased().player();
        Party participant = Party.anyLife(participantUniqueIdentifier);
        Optional<Exchange> withParticipant = exchange(attacks, killing.previousDeath(), killing.killingBlow(),
                Party.anyLife(deceased), participant, rule, killing.openers());
        if (withParticipant.isEmpty()) {
            return false;
        }
        if (!rule.defendOthers()) {
            return withParticipant.get().deceasedStruckFirst();
        }
        if (withParticipant.get().deceasedStruckFirst()) {
            return defendedFromAsBeforeLives(killing, participantUniqueIdentifier, deceased, withParticipant.get().firstBlow(), rule).isEmpty();
        }
        return defendedFromAsBeforeLives(killing, deceased, participantUniqueIdentifier, withParticipant.get().firstBlow(), rule).isPresent();
    }

    /**
     * As {@link #defendedFrom}, for a fight stored before lives were kept: each exchange is cut where
     * its first party last died, and the defended's with the stepper where the defended last died.
     * No grace: here a step-in is judged by the exchange alone, which goes on past a death.
     */
    private static @NotNull Optional<UUID> defendedFromAsBeforeLives(@NotNull Killing killing, @NotNull UUID against, @NotNull UUID stepper,
                                                                     int steppedIn, @NotNull AttributionRule rule) {
        if (!killing.toldOf(against, stepper)) {
            return Optional.empty();
        }
        List<AttackDto> attacks = killing.attacks();
        int againstsLastDeath = lastDeathOf(attacks, against, steppedIn);
        for (UUID defended : struckByAsBeforeLives(killing, against, againstsLastDeath, steppedIn, stepper)) {
            if (!killing.told(against, defended, stepper)) {
                continue;
            }
            int defendedsLastDeath = lastDeathOf(attacks, defended, steppedIn);
            if (exchange(attacks, defendedsLastDeath, steppedIn, Party.anyLife(defended), Party.anyLife(stepper), rule,
                    killing.openers()).isPresent()) {
                continue;
            }
            Optional<Exchange> withDefended = exchange(attacks, againstsLastDeath, steppedIn,
                    Party.anyLife(against), Party.anyLife(defended), rule, killing.openers());
            if (withDefended.isPresent() && withDefended.get().deceasedStruckFirst()
                    && defendedFromAsBeforeLives(killing, defended, against, withDefended.get().firstBlow(), rule).isEmpty()) {
                return Optional.of(defended);
            }
        }
        return Optional.empty();
    }

    /** Everyone this player struck or fired on after {@code after} and before {@code before}, other than the one named. */
    private static @NotNull Set<UUID> struckByAsBeforeLives(@NotNull Killing killing, @NotNull UUID by, int after, int before,
                                                           @NotNull UUID other) {
        Set<UUID> struck = new LinkedHashSet<>();
        for (int index = after + 1; index < before; index++) {
            AttackDto attack = killing.attacks().get(index);
            UUID struckSide = attack.answeringVictim();
            if (byTheDeceased(attack, by, killing.openers()) && !onTheDeceased(attack, by) && !struckSide.equals(other)) {
                struck.add(struckSide);
            }
        }
        return struck;
    }

    /** Where this player last died before {@code before}, or {@link #BEFORE_THE_FIRST_HIT}. */
    private static int lastDeathOf(@NotNull List<AttackDto> attacks, @NotNull UUID player, int before) {
        return LethalAttacks.lastLethalIndexOn(attacks, player, before).orElse(BEFORE_THE_FIRST_HIT);
    }

    /** Whether a hit is between these two: either one struck or fired on the other, or on a pet of theirs. */
    private static boolean isBetween(@NotNull AttackDto attack, @NotNull UUID deceased, @NotNull UUID other, @NotNull Openers openers) {
        return byTheDeceased(attack, deceased, openers) && on(attack, other, deceased)
                || by(attack, other, deceased, openers) && onTheDeceased(attack, deceased);
    }

    /**
     * The unbroken exchange between two parties, walked back from the blow at {@code from}: every hit
     * or shot between the two of them, in the lives each party names, until they went a whole window
     * without one, and never back past {@code cut}. Empty when there is none. The first party stands
     * in the deceased's place.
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
    private static @NotNull Optional<Exchange> exchange(
            @NotNull List<AttackDto> attacks,
            int cut,
            int from,
            @NotNull Party deceased,
            @NotNull Party other,
            @NotNull AttributionRule rule,
            @NotNull Openers openers
    ) {
        UUID deceasedId = deceased.player();
        UUID otherId = other.player();
        long reachedBackTo = attacks.get(from).timestamp().toEpochMilliUtc();
        Optional<Exchange> earliest = Optional.empty();
        for (int index = from; index > cut; index--) {
            AttackDto attack = attacks.get(index);

            boolean deceasedStruck = byTheDeceased(attack, deceasedId, openers) && on(attack, otherId, deceasedId);
            boolean otherStruck = by(attack, otherId, deceasedId, openers) && onTheDeceased(attack, deceasedId);
            if (!deceasedStruck && !otherStruck || !deceased.isOn(attack) || !other.isOn(attack)) {
                continue;
            }

            long struckAt = attack.timestamp().toEpochMilliUtc();
            if (rule.windowMs() > 0L && reachedBackTo - struckAt > rule.windowMs()) {
                break;
            }

            reachedBackTo = struckAt;
            earliest = Optional.of(new Exchange(index, deceasedStruck));
        }

        return earliest;
    }

    /**
     * Whether an attack is the deceased's: one they answer for, or one they dealt themselves.
     * <p>
     * Somebody answers for their pet's blows, so somebody whose wolf bit first started it and cannot
     * claim defence because the other player then hit them back. And when the deceased is itself a
     * pet, its blows are its own though its owner answers for them: the question is whether the pet
     * struck first.
     * <p>
     * A blow struck inside a duel started nothing, and read as one that did, it cleared whoever killed
     * the other duellist just after the duel ended. A blow on somebody who consented, or in a place
     * that makes no case, did start something ({@link Openers}): consent spares the attacker a charge,
     * and does not make the one they struck the aggressor when they answer. Read as nothing, the
     * consenting player who struck back was the one who started it, and was charged for the killing.
     */
    public static boolean byTheDeceased(@NotNull AttackDto attack, @NotNull UUID deceased, @NotNull Openers openers) {
        return openers.opens(attack) && (attack.answeringAttacker().equals(Optional.of(deceased)) || dealtBy(attack, deceased));
    }

    /** Whether an attack landed on the deceased: on them, or on a pet of theirs. */
    private static boolean onTheDeceased(@NotNull AttackDto attack, @NotNull UUID deceased) {
        return deceased.equals(attack.victimUniqueIdentifier()) || deceased.equals(attack.answeringVictim());
    }

    /** Whether somebody other than the deceased answers for an attack. */
    private static boolean by(@NotNull AttackDto attack, @NotNull UUID other, @NotNull UUID deceased, @NotNull Openers openers) {
        return openers.opens(attack) && !dealtBy(attack, deceased) && attack.answeringAttacker().equals(Optional.of(other));
    }

    /** Whether an attack landed on somebody other than the deceased, or on a pet of theirs. */
    private static boolean on(@NotNull AttackDto attack, @NotNull UUID other, @NotNull UUID deceased) {
        return !deceased.equals(attack.victimUniqueIdentifier()) && other.equals(attack.answeringVictim());
    }

    private static boolean dealtBy(@NotNull AttackDto attack, @NotNull UUID who) {
        return attack instanceof AttackerAttackDto attackerAttack && who.equals(attackerAttack.attackerUniqueIdentifier());
    }

    /**
     * One side of an exchange: a player in some lives of theirs - one, or several a pet's fight
     * carried them on through - or anybody in any life.
     *
     * @param lives the lives, or empty for any: a pet, which is judged on its own blows and dies once,
     *              and every party of a fight stored before lives were kept
     */
    private record Party(@NotNull UUID player, @NotNull Optional<Set<Integer>> lives) {

        static @NotNull Party anyLife(@NotNull UUID player) {
            return new Party(player, Optional.empty());
        }

        /** The player in this life, or in any when it is not known. */
        static @NotNull Party of(@NotNull UUID player, @NotNull OptionalInt life) {
            return life.isPresent() ? new Party(player, Optional.of(Set.of(life.getAsInt()))) : anyLife(player);
        }

        /** Whether this is one of the party's lives, or the party is of any life. */
        boolean is(int other) {
            return lives.map(of -> of.contains(other)).orElse(true);
        }

        /** Whether a hit is of one of the party's lives, or says nothing of their life. */
        boolean isOn(@NotNull AttackDto attack) {
            OptionalInt onIt = HitLives.of(attack, player);
            return onIt.isEmpty() || is(onIt.getAsInt());
        }

        /** The latest of the party's lives, or empty for a party of any. */
        @NotNull OptionalInt latest() {
            return lives.map(of -> of.stream().mapToInt(Integer::intValue).max()).orElse(OptionalInt.empty());
        }
    }

    /**
     * @param attacks       the fight's attacks, in the order they were dealt
     * @param deceased      who died, in the life that ended
     * @param killingBlow   the index of the blow that killed the deceased
     * @param previousDeath the index of the deceased's death before that one, or {@link #BEFORE_THE_FIRST_HIT};
     *                      read only for a fight stored before lives were kept
     * @param notices       who was told, in this fight, that they may step in
     * @param livesRecorded whether the fight was recorded with the life of each hit, which the killing
     *                      blow says for the whole judgement: a fight is recorded under one version
     * @param openers       which of the hits open an exchange
     */
    private record Killing(@NotNull List<AttackDto> attacks, @NotNull Party deceased, int killingBlow, int previousDeath,
                           @NotNull Collection<StepInNotice> notices, boolean livesRecorded, @NotNull Openers openers) {

        /**
         * Whether the participant, in their life, was told they may defend the defended's life from
         * the deceased's: by a notice that names all three lives. A party of no life - a pet - takes
         * any.
         */
        boolean toldIn(@NotNull Party against, @NotNull Party defended, @NotNull Party participant) {
            return notices.stream().anyMatch(notice -> notice.attacker().equals(against.player())
                    && notice.victim().equals(defended.player())
                    && notice.bystander().equals(participant.player())
                    && notice.lives().filter(lives -> against.is(lives.attackerLife()) && defended.is(lives.victimLife())
                            && participant.is(lives.bystanderLife())).isPresent());
        }

        /** Whether this player was told of any attack by the other, in any life. */
        boolean toldOf(@NotNull UUID attacker, @NotNull UUID bystander) {
            return notices.stream().anyMatch(notice -> notice.attacker().equals(attacker) && notice.bystander().equals(bystander));
        }

        /** Whether this player was told they may defend that person from the other, in any life. */
        boolean told(@NotNull UUID against, @NotNull UUID defended, @NotNull UUID participant) {
            for (StepInNotice notice : notices) {
                if (notice.attacker().equals(against) && notice.victim().equals(defended)
                        && notice.bystander().equals(participant)) {
                    return true;
                }
            }
            return false;
        }
    }

    /**
     * @param firstBlow           the index of the exchange's opening blow
     * @param deceasedStruckFirst whether the deceased dealt it
     */
    private record Exchange(int firstBlow, boolean deceasedStruckFirst) {
    }
}
