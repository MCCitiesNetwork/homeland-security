package com.minecraftcitiesnetwork.homelandsecurity.investigation.fight;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AttackerAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.StepInNotice;
import org.jetbrains.annotations.NotNull;

import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * One prune of a fight that goes on after a death: what of it a rule can still read.
 * <p>
 * It reads four things of the fight and nothing else: its hits, the life each player is in, when
 * each life ended, and who was told they may step in. Each fact is worked out once, when it is
 * built, so a prune costs about the number of hits. It holds the fight's own collections, not
 * copies: build it, read it, and let it go before the fight changes.
 */
final class FightPrune {

    private final @NotNull List<AttackDto> attacks;
    private final @NotNull Map<UUID, Integer> presentLives;
    private final @NotNull Map<PlayerLife, Long> endedAt;
    private final @NotNull List<StepInNotice> stepInNotices;
    private final @NotNull LifeEnds ends;
    private final @NotNull ReadableLives readable;
    private final @NotNull List<StepInNotice> notices;

    /**
     * @param attacks       the fight's hits, in the order they were dealt
     * @param presentLives  the life each player is in, as far as the fight's hits show
     * @param endedAt       when each life of a player in the fight ended
     * @param stepInNotices who was told they may step in, in the order they were told
     */
    FightPrune(@NotNull List<AttackDto> attacks, @NotNull Map<UUID, Integer> presentLives,
               @NotNull Map<PlayerLife, Long> endedAt, @NotNull List<StepInNotice> stepInNotices) {
        this.attacks = attacks;
        this.presentLives = presentLives;
        this.endedAt = endedAt;
        this.stepInNotices = stepInNotices;
        this.ends = lifeEnds();
        this.readable = readableLives(ends);
        this.notices = stillReadableNotices(readable, ends);
    }

    /** The notices a rule can still read ({@link #stillReadableNotices}), in the order they were told. */
    @NotNull List<StepInNotice> notices() {
        return notices;
    }

    /** Whether a life that ended then ended recently enough for the fight that goes on to hold its end. */
    boolean holdsTheEndAt(long ended) {
        return ends.withinTheHorizon(ended);
    }

    /**
     * The hits a rule can still read, in the order they were dealt.
     * <p>
     * A hit is kept for what a judgement still to come can read, never for what might yet be written.
     * Why that is enough:
     * <ul>
     *   <li>A death still to be judged is of a life somebody is in now ({@link #livesBeingWritten}), or
     *       of a life their pet's fight carries on into it. Every hit it reads of the deceased has that
     *       life on one side, and is kept as a hit of a present life.</li>
     *   <li>A participant's own exchange with the deceased is in those hits too.</li>
     *   <li>A step-in reads the hits between the defender's life and the defended's, and the blow that
     *       ended the defended's life. It counts only where a notice names the defender's life as its
     *       bystander's and the defended's as its victim's, so those hits are kept while such a notice
     *       is ({@link #toldOf}), with the lives a pet's fight carries each on through: that is the one
     *       thing a hit between two lives that are over is read for. The defended's life has the
     *       deceased's attack on it, so it is linked to the deceased's present life, and the blow that
     *       ended it is kept. That holds when the step-in is harm the defender left behind, landing
     *       after they died: the notice is kept while the defender's life can still be written.</li>
     *   <li>What might still be written matters in one place: a pet's fight. A life of the owner's that
     *       their pet fought in carries on into a later one by the first later hit between the two, so
     *       until that hit comes the earlier life may still join a present one. It is kept while the
     *       owner may still be dead and the pet bites for it, and while a hit of the opponent's life can
     *       still be written ({@link #mayYetCarryOn}). Both hits a carry is read from are kept together
     *       ({@link #keepWhatCarriesAreReadFrom}).</li>
     * </ul>
     * Each fact is worked out once per prune, in one pass over the hits or one walk of the few pet
     * fights, so a prune costs about the number of hits, and what is kept is about the hits of the lives
     * being lived, however long the fight has gone on. When each life ended is held by the fight
     * ({@link #lifeEnds}), never read again off what the prune kept.
     */
    @NotNull List<AttackDto> hits() {
        Map<UUID, Integer> lastDeaths = lastDeaths(attacks);
        Told told = toldOf(notices, readable.carries());
        Set<Integer> kept = IntStream.range(0, attacks.size())
                .filter(index -> readable.waitingToCarryOn().contains(index)
                        || stillReadable(attacks.get(index), index, lastDeaths, readable, told))
                .boxed()
                .collect(Collectors.toCollection(HashSet::new));
        // A carry between two lives of a participant's, each traded with a present life, groups them:
        // its two hits are read for as long as those lives are.
        readable.carries().reads().stream()
                .filter(read -> readable.linked().contains(new PlayerLife(read.owner(), read.from()))
                        && readable.linked().contains(new PlayerLife(read.owner(), read.into())))
                .forEach(read -> kept.add(read.lastPetHit()));
        keepWhatCarriesAreReadFrom(kept, readable.carries().reads(), attacks);
        return IntStream.range(0, attacks.size()).filter(kept::contains).mapToObj(attacks::get).toList();
    }

    /**
     * Keeps both hits a carry of a pet's fight is read from while either is kept, or any other hit of
     * the same pet's fight is: kept alone, one would be read with some other hit in place of the one let
     * go, and find a carry that is not there - a wolf's death, kept as the blow that last killed it,
     * read as the last hit of its fight. Keeping one pair can keep a hit another pair is read from, so
     * each hit newly kept is looked at in turn, until nothing more is.
     */
    private static void keepWhatCarriesAreReadFrom(@NotNull Set<Integer> kept, @NotNull List<PetFights.Read> carries,
                                                   @NotNull List<AttackDto> attacks) {
        if (carries.isEmpty()) {
            return;
        }
        // Each carry by the hits it is read from and by its pet's fight, so a hit kept finds the carries
        // it keeps without a walk of every carry: one pass, then a worklist of what was newly kept.
        Map<Integer, List<PetFights.Read>> byHit = new HashMap<>();
        Map<PetFights.PetFight, List<PetFights.Read>> byFight = new HashMap<>();
        carries.forEach(read -> {
            byHit.computeIfAbsent(read.lastPetHit(), _ -> new ArrayList<>()).add(read);
            byHit.computeIfAbsent(read.carriedOnBy(), _ -> new ArrayList<>()).add(read);
            byFight.computeIfAbsent(read.fight(), _ -> new ArrayList<>()).add(read);
        });
        Set<PetFights.PetFight> fightsSeen = new HashSet<>();
        Openers openers = Openers.of(attacks);
        Deque<Integer> toSee = new ArrayDeque<>(kept);
        while (!toSee.isEmpty()) {
            int index = toSee.pop();
            Stream.concat(byHit.getOrDefault(index, List.of()).stream(),
                            PetFights.fightsOf(attacks.get(index), openers).stream().filter(fightsSeen::add)
                                    .flatMap(fight -> byFight.getOrDefault(fight, List.of()).stream()))
                    .flatMap(read -> Stream.of(read.lastPetHit(), read.carriedOnBy()))
                    .filter(kept::add)
                    .forEach(toSee::push);
        }
    }

    /**
     * The notices a rule can still read. A notice told with lives proves only a step-in of the
     * bystander's life it names, against the attacker's life it names. So it is read while a death of
     * that life of the attacker can still be judged, and while that life of the bystander can still
     * step in or has stepped in. One stored before lives were kept is left to {@link FightDtoImp#forget} as it
     * always was.
     * <p>
     * Unlike a hit, a notice is kept while its bystander's life can still be written about
     * ({@link LifeEnds#stillWritable}), though nothing is on record of it yet: a bystander told who died
     * before acting can still step in with harm they left behind, and the notice is the only record
     * that they were told. Its attacker's life must be one a death still to be judged is of, so a fight
     * holds the notices of the lives being lived, not every telling of the last hours.
     */
    private @NotNull List<StepInNotice> stillReadableNotices(@NotNull ReadableLives readable, @NotNull LifeEnds ends) {
        return stepInNotices.stream().filter(notice -> notice.lives()
                .map(lives -> attackerStillJudged(notice.attacker(), lives.attackerLife(), readable)
                        && bystanderStillJudged(notice.bystander(), lives.bystanderLife(), readable, ends))
                .orElse(true)).toList();
    }

    /**
     * Whether a death of the attacker can still be judged in the life a notice names: it is a life
     * being written of ({@link #livesBeingWritten}), or one their pet's fight carries on into it or may
     * yet. Every death still to be judged is of one of those, so a notice of any other life of the
     * attacker's is read by nothing. An attacker the fight has no life for - a pet - is left to
     * {@link FightDtoImp#forget}, at its death.
     */
    private boolean attackerStillJudged(@NotNull UUID attacker, int life, @NotNull ReadableLives readable) {
        PlayerLife named = new PlayerLife(attacker, life);
        // A life later than any the fight has seen them in is one they are in, or are about to be.
        return !presentLives.containsKey(attacker) || life >= presentLives.get(attacker) || readable.present().contains(named);
    }

    /**
     * Whether the bystander's life a notice names can still step in, or has stepped in against
     * somebody whose death is still to be judged: it is a life a judgement can reach, or one that
     * ended too recently for harm it left behind not to land yet.
     */
    private boolean bystanderStillJudged(@NotNull UUID bystander, int life, @NotNull ReadableLives readable, @NotNull LifeEnds ends) {
        PlayerLife named = new PlayerLife(bystander, life);
        return !presentLives.containsKey(bystander) || readable.linked().contains(named) || ends.stillWritable(named);
    }

    /**
     * How long after the blow or death that ended a life the fight keeps what may still be written of
     * it: the notices that name it, and a pet's fight that may yet carry it on ({@link #hits}).
     * Twice the recorder's {@link PlayerLives#HORIZON}. A hit's time is local wall-clock time read as
     * if it were UTC, so a clock change of an hour must not let go of what the recorder can still
     * write.
     */
    static final @NotNull Duration KEPT_AFTER_A_LIFE = PlayerLives.HORIZON.multipliedBy(2);

    /**
     * The lives the prune reads by: those somebody is in now, and those a judgement of a death still
     * to come can reach.
     *
     * @param present each player's present life, and every life their pet's fight carries on into it
     *                ({@link PetFights.Carries#carryingInto})
     * @param linked  the present lives, and every life on a hit with one of them ({@link #linkedTo})
     * @param waitingToCarryOn the last hit of each pet's fight that may yet carry on ({@link #mayYetCarryOn})
     * @param carries every carry of a pet's fight, and the two hits each is read from ({@link PetFights.Read})
     */
    private record ReadableLives(@NotNull Set<PlayerLife> present, @NotNull Set<PlayerLife> linked,
                                 @NotNull Set<Integer> waitingToCarryOn, @NotNull PetFights.Carries carries) {
    }

    /**
     * For each life a kept notice names as its bystander's, the lives of the one it told them they
     * may defend, and the other way round, with the lives a pet's fight carries each on through: the
     * two whose hits say whether a defender was trading blows with the person they defended.
     */
    private static @NotNull Told toldOf(@NotNull List<StepInNotice> notices, @NotNull PetFights.Carries carries) {
        Told told = new Told(new HashSet<>(), new HashMap<>(), carries);
        notices.forEach(notice -> notice.lives().ifPresent(lives -> told.pairs().add(List.of(
                told.groupOf(new PlayerLife(notice.bystander(), lives.bystanderLife())),
                told.groupOf(new PlayerLife(notice.victim(), lives.victimLife()))))));
        return told;
    }

    /**
     * The pairs the kept notices name, each side as the group of lives a pet's fight carries it on
     * through, named by its lowest life: one entry for each notice, however many lives the groups hold.
     *
     * @param groups each life looked at so far, and the life its group is named by
     */
    private record Told(@NotNull Set<List<PlayerLife>> pairs, @NotNull Map<PlayerLife, PlayerLife> groups,
                        @NotNull PetFights.Carries carries) {

        /** Whether a kept notice names these two lives as its bystander's and its victim's, either way round. */
        boolean between(@NotNull PlayerLife one, @NotNull PlayerLife other) {
            if (pairs.isEmpty()) {
                return false;
            }
            PlayerLife first = groupOf(one);
            PlayerLife second = groupOf(other);
            return pairs.contains(List.of(first, second)) || pairs.contains(List.of(second, first));
        }

        @NotNull PlayerLife groupOf(@NotNull PlayerLife life) {
            PlayerLife known = groups.get(life);
            if (known != null) {
                return known;
            }
            Set<PlayerLife> group = carriedWith(carries, life);
            PlayerLife name = group.stream().min(Comparator.comparingInt(PlayerLife::life)).orElse(life);
            group.forEach(member -> groups.put(member, name));
            return name;
        }
    }

    /** This life, and every life of the same player a pet's fight carries it on from or into. */
    private static @NotNull Set<PlayerLife> carriedWith(@NotNull PetFights.Carries carries, @NotNull PlayerLife life) {
        Map<Integer, Set<Integer>> ofThePlayer = carries.into().getOrDefault(life.player(), Map.of());
        Set<Integer> found = new HashSet<>(List.of(life.life()));
        Deque<Integer> toSee = new ArrayDeque<>(List.of(life.life()));
        while (!toSee.isEmpty()) {
            int reached = toSee.pop();
            ofThePlayer.entrySet().stream()
                    .filter(carry -> carry.getKey() == reached || carry.getValue().contains(reached))
                    .flatMap(carry -> Stream.concat(Stream.of(carry.getKey()), carry.getValue().stream()))
                    .filter(found::add)
                    .forEach(toSee::push);
        }
        return found.stream().map(each -> new PlayerLife(life.player(), each)).collect(Collectors.toSet());
    }

    /** Each fact the prune reads, each worked out in one pass over the hits. */
    private @NotNull ReadableLives readableLives(@NotNull LifeEnds ends) {
        PetFights.Carries carries = PetFights.everyCarry(attacks);
        Set<PlayerLife> present = new HashSet<>();
        presentLives.forEach((player, life) -> livesBeingWritten(player, life, ends).forEach(written -> {
            present.add(written);
            carries.carryingInto(player, written.life(), fight -> mayYetCarryOn(fight, ends))
                    .forEach(earlier -> present.add(new PlayerLife(player, earlier)));
        }));
        // A fight still waiting is read from its last hit once it carries on, for as long as it may yet.
        Set<Integer> waiting = carries.waiting().stream().filter(fight -> mayYetCarryOn(fight, ends))
                .map(PetFights.Waiting::lastHit).collect(Collectors.toSet());
        return new ReadableLives(present, linkedTo(present), waiting, carries);
    }

    /**
     * The lives of a player's that hits are being written of: their present life, and while they may
     * still be dead in it, the life before, which their pet bites and is struck for until they come
     * back. A death older than {@link #KEPT_AFTER_A_LIFE} is past the recorder's horizon, and nothing is
     * written of the life it ended.
     */
    private static @NotNull List<PlayerLife> livesBeingWritten(@NotNull UUID player, int life, @NotNull LifeEnds ends) {
        PlayerLife present = new PlayerLife(player, life);
        PlayerLife before = new PlayerLife(player, life - 1);
        return life > 0 && ends.mayStillBeDead(present) && ends.stillWritable(before) ? List.of(present, before) : List.of(present);
    }

    /**
     * Whether a pet's fight still waiting may yet carry on into its owner's present life: a hit can
     * still be written of the opponent's life at its last hit. That is the life they are in, or one
     * that ended so recently that harm they left behind, or their own pet, can still strike for it
     * ({@link LifeEnds#stillWritable}). The one place a hit is kept for what may still be written: a
     * pet's fight carries on only by a hit of that life of the opponent's, and until it does, nothing
     * on record says it will.
     */
    private static boolean mayYetCarryOn(@NotNull PetFights.Waiting fight, @NotNull LifeEnds ends) {
        return fight.opponentLife().isPresent() && ends.stillWritable(new PlayerLife(fight.opponent(), fight.opponentLife().getAsInt()));
    }

    /**
     * When each life was first seen to have ended - the first hit showing its player in a later life -,
     * which lives were seen being lived, and when the fight's latest hit landed: what the prune reads
     * of what may still be written, from one pass.
     */
    private record LifeEnds(@NotNull Map<PlayerLife, Long> ended, @NotNull Map<UUID, Integer> present, @NotNull Set<PlayerLife> lived,
                            long latest) {

        /** Whether a life that ended then ended within {@link #KEPT_AFTER_A_LIFE} of the fight's latest moment. */
        boolean withinTheHorizon(long endedAt) {
            return latest - endedAt <= KEPT_AFTER_A_LIFE.toMillis();
        }

        /**
         * Whether something can still be written about this life: it is the life its player is in, or
         * the fight holds its end, within {@link #KEPT_AFTER_A_LIFE} of the fight's latest moment. Until
         * then harm begun in it can still land, and a pet can still bite or be struck for it, though
         * nothing of the kind is on record yet. A life before the present one whose end the fight no
         * longer holds ended longer ago than that.
         */
        boolean stillWritable(@NotNull PlayerLife life) {
            if (life.life() >= present.getOrDefault(life.player(), 0)) {
                return true;
            }
            Long at = ended.get(life);
            return at != null && withinTheHorizon(at);
        }

        /**
         * Whether the player may still be dead in this life, their present one: no hit of it has been
         * dealt by them or on them. While they are, their pet bites and is struck for the life before.
         */
        boolean mayStillBeDead(@NotNull PlayerLife present) {
            return !lived.contains(present);
        }
    }

    /** The lives the fight holds the ends of, and the lives its hits show being lived: one pass. */
    private @NotNull LifeEnds lifeEnds() {
        Set<PlayerLife> lived = new HashSet<>();
        attacks.forEach(attack -> {
            attack.answeringAttacker().ifPresent(attacker -> HitLives.of(attack, attacker).ifPresent(life -> lived.add(new PlayerLife(attacker, life))));
            HitLives.of(attack, attack.answeringVictim()).ifPresent(life -> lived.add(new PlayerLife(attack.answeringVictim(), life)));
        });
        long latestHit = attacks.stream().mapToLong(attack -> attack.timestamp().toEpochMilliUtc()).max().orElse(Long.MIN_VALUE);
        long latest = Math.max(latestHit, endedAt.values().stream().mapToLong(Long::longValue).max().orElse(Long.MIN_VALUE));
        return new LifeEnds(endedAt, presentLives, lived, latest);
    }

    /** Where each player who died in these hits last died: the index of the blow that killed them. */
    private static @NotNull Map<UUID, Integer> lastDeaths(@NotNull List<AttackDto> attacks) {
        Map<UUID, Integer> lastDeaths = new HashMap<>();
        for (int index = 0; index < attacks.size(); index++) {
            AttackDto attack = attacks.get(index);
            if (attack.wasLethal() && attack.wasHit()) {
                lastDeaths.put(attack.victimUniqueIdentifier(), index);
            }
        }
        return lastDeaths;
    }

    /**
     * Every life on a hit with one of these lives, and these lives themselves: the lives a judgement
     * of a death of somebody living now can reach. A participant's life that ended, which traded hits
     * with the deceased; the person the deceased was attacking, in the life they were attacked in.
     */
    private @NotNull Set<PlayerLife> linkedTo(@NotNull Set<PlayerLife> present) {
        Set<PlayerLife> linked = new HashSet<>(present);
        attacks.stream().filter(HitLives::isRecorded).forEach(attack -> {
            List<PlayerLife> sides = sides(attack);
            if (sides.stream().anyMatch(present::contains)) {
                linked.addAll(sides);
            }
        });
        return linked;
    }

    /** The life of each player who answers for one side of a recorded hit. */
    private static @NotNull List<PlayerLife> sides(@NotNull AttackDto attack) {
        List<PlayerLife> sides = new ArrayList<>(2);
        attack.answeringAttacker().ifPresent(attacker -> sides.add(new PlayerLife(attacker, attack.attackerLife().getAsInt())));
        sides.add(new PlayerLife(attack.answeringVictim(), attack.victimSideLife().getAsInt()));
        return sides;
    }

    /**
     * Whether a rule can still read this hit.
     * <p>
     * A rule judges the death of somebody living now, and reads the hits of that player's present
     * life; the hits between two lives that each traded a hit with it - a defender who stepped in, in
     * a life of theirs that has ended, and the person they defended, which says whether the two were
     * trading blows - and the blow that ended a life it reads, which says whether the defended was
     * already dead when somebody stepped in. So a hit recorded with lives is read while one of its
     * sides is a present life, while it is between two lives a judgement can still reach - linked to a
     * present one ({@link #linkedTo}) - or while it is the blow that ended such a life.
     * <p>
     * A hit stored before lives were kept is read while somebody on either end of it has not died
     * since: who was hit and whose side they were on, who dealt it and who answers for it. Every rule
     * reads a player's part in a fight from after their last death, so a hit dealt before the last
     * death of everybody on it is read by none.
     * <p>
     * Either way a hit dealt or taken by a pet is kept while the pet has not died since, since a pet
     * killed is judged on its own blows, and the blow that last killed somebody is always kept: it is
     * how the rules know where that player's present life began.
     */
    private static boolean stillReadable(@NotNull AttackDto attack, int index, @NotNull Map<UUID, Integer> lastDeaths,
                                         @NotNull ReadableLives readable, @NotNull Told told) {
        Set<PlayerLife> present = readable.present();
        Set<PlayerLife> linked = readable.linked();
        if (lastDeaths.getOrDefault(attack.victimUniqueIdentifier(), -1) == index) {
            return true;
        }
        Set<UUID> ends = new HashSet<>();
        ends.add(attack.victimUniqueIdentifier());
        if (attack instanceof AttackerAttackDto dealt) {
            ends.add(dealt.attackerUniqueIdentifier());
        }
        if (HitLives.isRecorded(attack)) {
            List<PlayerLife> sides = sides(attack);
            PlayerLife struckLife = new PlayerLife(attack.answeringVictim(), attack.victimSideLife().getAsInt());
            boolean endedAReadLife = attack.wasLethal() && attack.wasHit()
                    && attack.victimUniqueIdentifier().equals(attack.answeringVictim())
                    && linked.contains(struckLife);
            boolean betweenTheTold = attack.answeringAttacker().isPresent()
                    && told.between(sides.getFirst(), sides.getLast());
            // And between any two lives that each traded a hit with a present one, as before notices
            // were read for it: the rules read those hits in more ways than the step-in.
            boolean betweenLinkedLives = attack.answeringAttacker().isPresent() && linked.containsAll(sides);
            if (sides.stream().anyMatch(present::contains) || betweenTheTold || betweenLinkedLives || endedAReadLife) {
                return true;
            }
            // Only the ends nobody answers for by name: a pet that dealt it or was struck.
            attack.answeringAttacker().ifPresent(ends::remove);
            ends.remove(attack.answeringVictim());
        } else {
            ends.add(attack.answeringVictim());
            attack.answeringAttacker().ifPresent(ends::add);
        }
        return ends.stream().anyMatch(end -> lastDeaths.getOrDefault(end, -1) < index);
    }

    /** One life of one player. */
    record PlayerLife(@NotNull UUID player, int life) {
    }
}
