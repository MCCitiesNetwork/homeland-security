package com.minecraftcitiesnetwork.homelandsecurity.investigation.fight;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AttackDto;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.stream.IntStream;

/**
 * A pet does not die with its owner. Where its fight with somebody was still going when its owner
 * came back to it, the owner's next life carries that fight on, and the two lives are one exchange
 * with that somebody. The one definition of when that is, which the self-defence rule and routing
 * both read: routing passes the window from {@code FightLimits}, the rule from its
 * {@code AttributionRule}, and both are the same setting.
 */
public final class PetFights {

    private PetFights() {
    }

    /**
     * The life of the owner's that their pet's fight with the opponent, in life {@code life} of the
     * owner, carried on into - or empty when it carried on into none.
     * <p>
     * It carries on when the last hit of that life between the owner's pet and the opponent - its
     * bites, the blows on it, those while the owner was dead among them - and the first later hit
     * between the owner's side, pet or owner, and the opponent in a later life of the owner's are no
     * further apart than the window. That later life is the next one with a hit between the two,
     * whichever number it is: a life the owner died in again before anything of it was written is
     * passed over. The opponent must still be in the life they were in at the pet's last hit: a pet's
     * fight with somebody who has died since carries nothing on into their next life. A duel's hit
     * starts nothing, and carries nothing on; a hit on somebody who consented, or in a place that makes
     * no case, does ({@link Openers}).
     *
     * @param upTo     the last hit read; nothing after it is
     * @param windowMs the longest lull an exchange goes on through; zero or less means any
     * @param openers  which of these hits open an exchange
     */
    public static @NotNull OptionalInt carriedInto(@NotNull List<AttackDto> attacks, int upTo, @NotNull UUID owner, int life,
                                                   @NotNull UUID opponent, long windowMs, @NotNull Openers openers) {
        OptionalInt lastPetHit = IntStream.rangeClosed(0, upTo)
                .filter(index -> isAPetFightHit(attacks.get(index), owner, life, opponent, openers))
                .max();
        if (lastPetHit.isEmpty()) {
            return OptionalInt.empty();
        }
        AttackDto petHit = attacks.get(lastPetHit.getAsInt());
        OptionalInt nextLife = IntStream.rangeClosed(lastPetHit.getAsInt() + 1, upTo)
                .filter(index -> isBetweenTheTwo(attacks.get(index), owner, opponent, openers)
                        && HitLives.of(attacks.get(index), owner).orElse(-1) > life)
                .findFirst()
                .stream()
                .filter(index -> HitLives.of(attacks.get(index), opponent).equals(HitLives.of(petHit, opponent)))
                .filter(index -> windowMs <= 0L
                        || attacks.get(index).timestamp().toEpochMilliUtc() - petHit.timestamp().toEpochMilliUtc() <= windowMs)
                .findFirst();
        return nextLife.isEmpty() ? OptionalInt.empty() : HitLives.of(attacks.get(nextLife.getAsInt()), owner);
    }

    /** Every life of the owner's on a hit between their pet and the opponent, up to {@code upTo}: the lives a fight can carry on from. */
    public static @NotNull IntStream livesOfThePetsFight(@NotNull List<AttackDto> attacks, int upTo, @NotNull UUID owner,
                                                        @NotNull UUID opponent, @NotNull Openers openers) {
        return IntStream.rangeClosed(0, upTo)
                .mapToObj(attacks::get)
                .filter(attack -> isBetweenTheTwo(attack, owner, opponent, openers) && HitLives.isAPetHitOf(attack, owner))
                .mapToInt(attack -> HitLives.of(attack, owner).orElse(-1))
                .filter(life -> life >= 0)
                .distinct();
    }

    /**
     * Every carry {@link #carriedInto} can find in these hits under any window, from one pass: what
     * a fight keeps by. A window only ever lets a carry go, so these are all the carries any rule can
     * read, and more.
     *
     * @param into    for each owner, each life whose pet's fight carried on, and the lives it carried into
     * @param waiting each pet's fight that has carried on into nothing yet: no hit between the two has
     *                been dealt since in a later life of the owner's. It may yet carry on, into whichever
     *                life of theirs is next to have one
     * @param reads   the two hits each carry found is read from ({@link Read})
     */
    public record Carries(@NotNull Map<UUID, Map<Integer, Set<Integer>>> into, @NotNull List<Waiting> waiting,
                          @NotNull List<Read> reads) {

        /**
         * The lives of the owner's that carry on into this one, and the lives that carry on into those,
         * and so on, with the lives of a fight still waiting that may yet.
         *
         * @param mayYet whether a fight still waiting may yet carry on into this life
         */
        public @NotNull Set<Integer> carryingInto(@NotNull UUID owner, int life, @NotNull Predicate<Waiting> mayYet) {
            Map<Integer, Set<Integer>> ofTheOwner = into.getOrDefault(owner, Map.of());
            Set<Integer> found = new HashSet<>();
            Deque<Integer> toSee = new ArrayDeque<>(List.of(life));
            waiting.stream().filter(fight -> fight.owner().equals(owner) && fight.life() < life && mayYet.test(fight))
                    .forEach(fight -> {
                        if (found.add(fight.life())) {
                            toSee.push(fight.life());
                        }
                    });
            while (!toSee.isEmpty()) {
                int reached = toSee.pop();
                ofTheOwner.entrySet().stream()
                        .filter(carry -> carry.getValue().contains(reached) && found.add(carry.getKey()))
                        .forEach(carry -> toSee.push(carry.getKey()));
            }
            return found;
        }
    }

    /**
     * The two hits a carry is read from: the last hit of the pet's fight in the life it carries on
     * from, and the first later hit between the two, in a later life of the owner's. Without either,
     * another hit between them would be read in its place, and a carry that is not there could be
     * found.
     */
    public record Read(int lastPetHit, int carriedOnBy, @NotNull UUID owner, int from, int into, @NotNull UUID opponent) {

        /** The pet's fight this carry is of: the owner, the life it was fought in, the opponent. */
        public @NotNull PetFight fight() {
            return new PetFight(owner, from, opponent);
        }
    }

    /**
     * The pet's fights a hit is of, each as {@link Read#fight}: one for each side whose pet dealt it or
     * was struck, against whoever answers on the other side. A carry is read from the last of these, so
     * while any is kept the hits the carry is read from must be too.
     */
    public static @NotNull List<PetFight> fightsOf(@NotNull AttackDto attack, @NotNull Openers openers) {
        if (!HitLives.isRecorded(attack) || !openers.opens(attack) || attack.answeringAttacker().isEmpty()) {
            return List.of();
        }
        UUID attacker = attack.answeringAttacker().get();
        UUID victim = attack.answeringVictim();
        List<PetFight> fights = new ArrayList<>(2);
        if (HitLives.isAPetHitOf(attack, attacker)) {
            fights.add(new PetFight(attacker, attack.attackerLife().getAsInt(), victim));
        }
        if (HitLives.isAPetHitOf(attack, victim)) {
            fights.add(new PetFight(victim, attack.victimSideLife().getAsInt(), attacker));
        }
        return fights;
    }

    /** One pet's fight: its owner, the owner's life it was fought in, and who it was with. */
    public record PetFight(@NotNull UUID owner, int life, @NotNull UUID opponent) {
    }

    /**
     * A pet's fight that has carried on into nothing yet.
     *
     * @param owner        whose pet it is
     * @param life         the owner's life it was fought in
     * @param opponent     who it was with
     * @param opponentLife the opponent's life at its last hit: it carries on only by a hit of that life of theirs
     * @param lastHit      the index of its last hit
     */
    public record Waiting(@NotNull UUID owner, int life, @NotNull UUID opponent, @NotNull OptionalInt opponentLife, int lastHit) {
    }

    /** Every carry in these hits, as {@link Carries} says. One pass, in the order the hits were dealt. */
    public static @NotNull Carries everyCarry(@NotNull List<AttackDto> attacks) {
        Map<UUID, Map<Integer, Set<Integer>>> into = new HashMap<>();
        List<Read> reads = new ArrayList<>();
        Map<List<UUID>, TreeMap<Integer, LastPetHit>> waiting = new HashMap<>();
        Openers openers = Openers.of(attacks);
        IntStream.range(0, attacks.size())
                .filter(index -> HitLives.isRecorded(attacks.get(index)) && openers.opens(attacks.get(index))
                        && attacks.get(index).answeringAttacker().isPresent())
                .forEach(index -> {
                    AttackDto attack = attacks.get(index);
                    UUID attacker = attack.answeringAttacker().orElseThrow();
                    UUID victim = attack.answeringVictim();
                    if (!attacker.equals(victim)) {
                        carryOn(attacks, index, attacker, victim, waiting, into, reads);
                        carryOn(attacks, index, victim, attacker, waiting, into, reads);
                    }
                });
        List<Waiting> stillWaiting = waiting.entrySet().stream()
                .flatMap(pair -> pair.getValue().entrySet().stream().map(fight ->
                        new Waiting(pair.getKey().getFirst(), fight.getKey(), pair.getKey().getLast(), fight.getValue().opponentLife(),
                                fight.getValue().index())))
                .toList();
        return new Carries(into, stillWaiting, reads);
    }

    /** The last hit of a pet's fight in one life of its owner's, and the opponent's life on it. */
    private record LastPetHit(int index, @NotNull OptionalInt opponentLife) {
    }

    /** One hit between the owner's side and the opponent, read for the owner: what it carries on, and what it may yet. */
    private static void carryOn(@NotNull List<AttackDto> attacks, int index, @NotNull UUID owner, @NotNull UUID opponent,
                                @NotNull Map<List<UUID>, TreeMap<Integer, LastPetHit>> waiting,
                                @NotNull Map<UUID, Map<Integer, Set<Integer>>> into, @NotNull List<Read> reads) {
        AttackDto attack = attacks.get(index);
        int life = HitLives.of(attack, owner).orElseThrow();
        TreeMap<Integer, LastPetHit> ofThePair = waiting.computeIfAbsent(List.of(owner, opponent), _ -> new TreeMap<>());
        Map<Integer, LastPetHit> carriedOn = ofThePair.headMap(life, false);
        carriedOn.forEach((earlier, petHit) -> {
            reads.add(new Read(petHit.index(), index, owner, earlier, life, opponent));
            if (petHit.opponentLife().equals(HitLives.of(attack, opponent))) {
                into.computeIfAbsent(owner, _ -> new HashMap<>()).computeIfAbsent(earlier, _ -> new HashSet<>()).add(life);
            }
        });
        carriedOn.clear();
        if (HitLives.isAPetHitOf(attack, owner)) {
            ofThePair.put(life, new LastPetHit(index, HitLives.of(attack, opponent)));
        }
    }

    private static boolean isAPetFightHit(@NotNull AttackDto attack, @NotNull UUID owner, int life, @NotNull UUID opponent,
                                          @NotNull Openers openers) {
        return isBetweenTheTwo(attack, owner, opponent, openers) && HitLives.isAPetHitOf(attack, owner)
                && HitLives.of(attack, owner).orElse(-1) == life;
    }

    private static boolean isBetweenTheTwo(@NotNull AttackDto attack, @NotNull UUID owner, @NotNull UUID opponent,
                                           @NotNull Openers openers) {
        return HitLives.isRecorded(attack) && openers.opens(attack) && HitLives.isBetween(attack, owner, opponent);
    }
}
