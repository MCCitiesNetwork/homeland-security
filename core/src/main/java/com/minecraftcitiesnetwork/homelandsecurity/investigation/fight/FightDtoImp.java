package com.minecraftcitiesnetwork.homelandsecurity.investigation.fight;

import com.minecraftcitiesnetwork.homelandsecurity.api.data.LocationDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.data.TimestampDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.FightDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.StepInNotice;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.DamageManager;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * Represents a combat sequence between one or more attackers and a victim.
 * <p>
 * This implementation is intentionally mutable to allow an "ongoing fight" to be accumulated
 * and then closed by setting the end timestamp. Public getters still expose read-only views.
 */
@SuppressWarnings("serial")
public class FightDtoImp implements FightDto {

    private final @NotNull TimestampDto fightStart;
    private @NotNull TimestampDto fightEnd;
    private final @NotNull List<AttackDto> attacks;
    private final @NotNull DamageManager damageManager;
    private final @NotNull Set<UUID> involvedPlayers;
    private final @NotNull UUID fightUniqueIdentifier;

    /** Who was told they may step in, in the order they were told. */
    private final @NotNull List<StepInNotice> stepInNotices = new ArrayList<>();

    /**
     * Every attacker/victim pair that has exchanged an attack (a hit or a miss) so far, unordered.
     * Kept alongside {@link #attacks} rather than derived from it on demand: routing asks "have these
     * two ever come at each other" on every single attack this fight ever sees, including every shot
     * of a gunfight, and a large brawl can carry far more attacks than a duel does - a scan over the
     * whole list for each new pair would grow with it.
     */
    private final @NotNull Set<UnorderedPair> exchangedPairs = new HashSet<>();

    /**
     * Which of this fight's hits open an exchange ({@link Openers}), noted as each is added. A live
     * fight's hits carry their reason; one loaded from rows stored before the reason was kept is read
     * per pair.
     */
    private final @NotNull Openers openers = Openers.of(List.of());

    /**
     * The life each player is in as far as this fight's hits show ({@link HitLives#present}): kept as
     * hits are added, so routing reads it without a scan.
     */
    private final @NotNull Map<UUID, Integer> presentLives = new HashMap<>();

    /**
     * When each life of a player in this fight ended, on the clock the hits are stamped by: told by
     * the recorder at every death of a player in it ({@link #lifeEnded}), the deaths it never holds a
     * blow for included, or seen in a hit as it is added. A fact the fight holds, never read again off
     * the hits it has kept: once the blow that ended a life is let go, the hits left would say it ended
     * later than it did. Let go itself {@link FightPrune#KEPT_AFTER_A_LIFE} after the end.
     */
    private final @NotNull Map<FightPrune.PlayerLife, Long> lifeEnds = new HashMap<>();

    /** The notices told with lives, by the exchange they tell of, so a blow finds its own without a scan. */
    private final @NotNull Map<ToldExchange, List<StepInNotice>> noticesByExchange = new HashMap<>();

    /**
     * When this fight last saw a hit, on the wall clock ({@link System#currentTimeMillis()}).
     * <p>
     * Kept apart from the attack timestamps on purpose: staleness is measured against the wall
     * clock, so it has to be stamped by the wall clock. {@link TimestampDto#toEpochMilliUtc()}
     * cannot be compared against it - it reads local wall-clock fields as if they were UTC, so on
     * any server not running UTC it is off by the zone offset, which once made every fight look
     * hours idle and got it evicted on the very next hit.
     * <p>
     * Main thread only: written as a hit is added and as a pruned fight is carried on, read by
     * {@code FightRouting}. A save reads the attacks and notices, never this.
     */
    private long lastActivityAtEpochMs = System.currentTimeMillis();

    /**
     * Where this fight's most recent hit landed, or null while it has seen none.
     * <p>
     * Routing needs somewhere to measure from. Participation alone chains fights across the map:
     * A brawls with B, B walks two thousand blocks and is hit by C, and C's later murder is filed
     * into A's brawl because C is now "in" it. A fight follows the people in it - each hit only has
     * to be near the last one - but it no longer teleports.
     * <p>
     * Main thread only, like {@link #lastActivityAtEpochMs}.
     */
    private @Nullable LocationDto lastAttackLocation;

    public FightDtoImp(
            @NotNull TimestampDto fightStart,
            @NotNull TimestampDto fightEnd,
            @NotNull Collection<AttackDto> attacks,
            @NotNull Collection<UUID> involvedPlayers,
            @NotNull UUID fightUniqueIdentifier
    ) {
        this.fightStart = Objects.requireNonNull(fightStart, "fightStart");
        this.fightEnd = Objects.requireNonNull(fightEnd, "fightEnd");
        this.attacks = new ArrayList<>(Objects.requireNonNull(attacks, "attacks"));
        this.damageManager = new DamageManagerImp();
        // Every hit first: whether an old lawful hit opened anything turns on whether the other side
        // landed one too, before or after it.
        this.attacks.forEach(openers::note);
        for (AttackDto attack : this.attacks) {
            this.damageManager.addDamage(attack);
            recordExchangedPair(attack, isOfPresentLives(attack));
            noteLives(attack);
            // A death ends every exchange the dead player was in: the rules read nothing between
            // two people from before either of them last died, and neither does this.
            if (attack.wasLethal() && attack.wasHit()) {
                forgetExchangesOf(attack.victimUniqueIdentifier());
            }
        }
        this.involvedPlayers = new HashSet<>(Objects.requireNonNull(involvedPlayers, "involvedPlayers"));
        this.fightUniqueIdentifier = Objects.requireNonNull(fightUniqueIdentifier, "fightUniqueIdentifier");
        this.lastAttackLocation = this.attacks.isEmpty()
                ? null
                : this.attacks.get(this.attacks.size() - 1).location();
    }

    /**
     * Creates a new fight with empty attacks and involved players, starting now.
     */
    public static @NotNull FightDtoImp start(@NotNull TimestampDto start, @NotNull UUID fightId) {
        return new FightDtoImp(start, start, Collections.emptyList(), Collections.emptyList(), fightId);
    }

    /** Records that a bystander was told they may step in. */
    public void addStepInNotice(@NotNull StepInNotice notice) {
        this.stepInNotices.add(Objects.requireNonNull(notice, "notice"));
        index(notice);
    }

    private void index(@NotNull StepInNotice notice) {
        notice.lives().ifPresent(lives -> noticesByExchange.computeIfAbsent(
                new ToldExchange(notice.attacker(), lives.attackerLife(), notice.victim(), lives.victimLife()), _ -> new ArrayList<>()).add(notice));
    }

    /** The notices told of this life of the attacker on this life of the victim. */
    public @NotNull List<StepInNotice> noticesOf(@NotNull UUID attacker, int attackerLife, @NotNull UUID victim, int victimLife) {
        return List.copyOf(noticesByExchange.getOrDefault(new ToldExchange(attacker, attackerLife, victim, victimLife), List.of()));
    }

    /** An exchange a notice tells of: one life of the attacker's on one life of the victim's. */
    private record ToldExchange(@NotNull UUID attacker, int attackerLife, @NotNull UUID victim, int victimLife) {
    }

    /**
     * A player in this fight died: the life given has ended, now, whether or not the fight holds the
     * blow. Told by the recorder at every death of a player, their own TNT and a death somewhere else
     * included, so harm of the life that ended is never taken as of the present one, and the next
     * blow with them is a first blow.
     *
     * @param atMillis when, on the clock the hits are stamped by ({@link TimestampDto#toEpochMilliUtc})
     */
    public void lifeEnded(@NotNull UUID player, int endedLife, long atMillis) {
        Objects.requireNonNull(player, "player");
        int known = presentLives.getOrDefault(player, endedLife);
        IntStream.rangeClosed(Math.min(known, endedLife), endedLife)
                .forEach(life -> lifeEnds.putIfAbsent(new FightPrune.PlayerLife(player, life), atMillis));
        presentLives.merge(player, endedLife + 1, Math::max);
        forgetExchangesOf(player);
    }

    /**
     * When a life of a player ended, on the clock the hits are stamped by, or empty when the fight
     * knows of no end to it.
     */
    public @NotNull OptionalLong lifeEndedAt(@NotNull UUID player, int life) {
        Long at = lifeEnds.get(new FightPrune.PlayerLife(player, life));
        return at == null ? OptionalLong.empty() : OptionalLong.of(at);
    }

    /** The life the fight knows this player to be in, or empty for one it has never seen. */
    public @NotNull OptionalInt presentLifeOf(@NotNull UUID player) {
        Integer life = presentLives.get(player);
        return life == null ? OptionalInt.empty() : OptionalInt.of(life);
    }

    @Override
    public @NotNull Collection<StepInNotice> stepInNotices() {
        return Collections.unmodifiableList(stepInNotices);
    }

    /**
     * Adds a new damage entry to this fight.
     */
    public void addAttack(@NotNull AttackDto attackDto) {
        Objects.requireNonNull(attackDto, "damageDto");
        this.attacks.add(attackDto);
        this.damageManager.addDamage(attackDto);
        openers.note(attackDto);
        recordExchangedPair(attackDto, isOfPresentLives(attackDto));
        noteLives(attackDto);
        // Only somebody's attack keeps a fight going. A creature's bite and a fall are written into
        // it, and a fight they kept alive never went quiet: somebody punched once and then left to
        // fight zombies stayed in that brawl, and in combat, for as long as the zombies kept coming.
        if (attackDto.answeringAttacker().isPresent()) {
            this.lastActivityAtEpochMs = System.currentTimeMillis();
        }
        this.lastAttackLocation = attackDto.location();
    }

    /**
     * Whether this attacker and victim have exchanged an attack before, either direction, hit or
     * miss - an O(1) lookup against {@link #exchangedPairs} rather than a scan of every attack this
     * fight has ever recorded.
     */
    public boolean hasExchanged(@NotNull UUID attackerId, @NotNull UUID victimId) {
        return exchangedPairs.contains(UnorderedPair.of(attackerId, victimId));
    }

    /**
     * The players this one has an exchange going with, by who answers on each side. A player they
     * only struck lawfully, inside a duel say, is not one: that starts no exchange.
     */
    public @NotNull Set<UUID> exchangedWith(@NotNull UUID player) {
        return exchangedPairs.stream()
                .filter(pair -> pair.first().equals(player) || pair.second().equals(player))
                .map(pair -> pair.first().equals(player) ? pair.second() : pair.first())
                .collect(Collectors.toUnmodifiableSet());
    }

    /**
     * Whether a hit is of the life each of its sides is in, as far as this fight has seen: not harm
     * somebody left behind when they died, and not a blow on a pet whose owner was dead. Asked before
     * the hit is added. A hit stored before lives were kept says nothing, and is taken as it is.
     */
    public final boolean isOfPresentLives(@NotNull AttackDto attack) {
        if (!HitLives.isRecorded(attack)) {
            return true;
        }
        boolean attackersLife = attack.answeringAttacker()
                .map(attacker -> attack.attackerLife().getAsInt() >= presentLives.getOrDefault(attacker, 0))
                .orElse(true);
        return attackersLife && attack.victimSideLife().getAsInt() >= presentLives.getOrDefault(attack.answeringVictim(), 0);
    }

    /**
     * Whether a hit carries on a pet's fight into its owner's next life, as {@link PetFights} defines
     * it: then the owner's first blow with that somebody in the life they came back to is no first
     * blow. Asked of each side of the hit, before it is added. It reads the whole fight, so routing
     * asks it last, only of a hit that would otherwise be a first exchange.
     *
     * @param lullMillis the longest lull an exchange goes on through; zero or less means any
     */
    public final boolean continuesAPetsFight(@NotNull AttackDto attack, long lullMillis) {
        if (!HitLives.isRecorded(attack) || attack.answeringAttacker().isEmpty()) {
            return false;
        }
        List<AttackDto> withIt = new ArrayList<>(attacks);
        withIt.add(attack);
        UUID attacker = attack.answeringAttacker().get();
        UUID victim = attack.answeringVictim();
        Openers withItsOpeners = Openers.of(withIt);
        return carriesOn(withIt, attacker, attack.attackerLife().getAsInt(), victim, lullMillis, withItsOpeners)
                || carriesOn(withIt, victim, attack.victimSideLife().getAsInt(), attacker, lullMillis, withItsOpeners);
    }

    private static boolean carriesOn(@NotNull List<AttackDto> withIt, @NotNull UUID owner, int life, @NotNull UUID opponent,
                                     long lullMillis, @NotNull Openers openers) {
        int last = withIt.size() - 1;
        return PetFights.livesOfThePetsFight(withIt, last, owner, opponent, openers)
                .filter(earlier -> earlier < life)
                .anyMatch(earlier -> PetFights.carriedInto(withIt, last, owner, earlier, opponent, lullMillis, openers)
                        .equals(OptionalInt.of(life)));
    }

    private void noteLives(@NotNull AttackDto attack) {
        attack.answeringAttacker().ifPresent(attacker -> noteLife(attack, attacker));
        noteLife(attack, attack.answeringVictim());
    }

    private void noteLife(@NotNull AttackDto attack, @NotNull UUID player) {
        HitLives.after(attack, player).ifPresent(life -> {
            // Every life the hit shows to be over, from the one the fight knew them in, ended by now.
            int known = presentLives.getOrDefault(player, HitLives.of(attack, player).orElse(life));
            long at = attack.timestamp().toEpochMilliUtc();
            IntStream.range(known, life).forEach(ended -> lifeEnds.putIfAbsent(new FightPrune.PlayerLife(player, ended), at));
            presentLives.merge(player, life, Math::max);
        });
    }

    private void recordExchangedPair(@NotNull AttackDto attackDto, boolean ofPresentLives) {
        // A duel's hit starts no exchange. Counted as one, the blows of a duel made the two
        // duellists old acquaintances, and the first blow struck after the duel ended told nobody:
        // not the player struck, and nobody near who might have stepped in. A hit on somebody who
        // consented, or in a place that makes no case, does start one (see Openers).
        if (!openers.opens(attackDto)) {
            return;
        }
        // Nor does harm somebody left behind when they died, or a blow on a pet whose owner is dead:
        // each is of a life that ended, and the first blow between the two in the lives they are
        // living now must still be told as one.
        if (!ofPresentLives) {
            return;
        }
        // Whoever answers on each side, not who was there: an owner and their wolf are one side of
        // an exchange, and lit TNT is its lighter's.
        UUID victimId = attackDto.answeringVictim();
        attackDto.answeringAttacker()
                .filter(attackerId -> !attackerId.equals(victimId))
                .ifPresent(attackerId -> exchangedPairs.add(UnorderedPair.of(attackerId, victimId)));
    }

    /**
     * Forgets every exchange this player was in, and every notice that tells of them attacking: after
     * they have died, their next blow, or the next blow on them, is told as a first blow, and nothing
     * told of their attacks in the life that ended speaks of their next one.
     * <p>
     * A notice that names them only as the one attacked is kept. Somebody told they may defend
     * them, who stepped in while they lived, is still their defender when the attacker is killed
     * after them, and the rule keeps that: it refuses a step-in that began after the defended died
     * by itself. Forgotten with them, the one who stepped in was charged for the attacker's death.
     * <p>
     * A notice that told them they may step in is kept too, when it says which life it told them in:
     * it proves a step-in of that life and of no other, so a defender who stepped in and then died is
     * still cleared for it, and the life they come back to needs a telling of its own. One stored
     * before lives were kept says nothing of the life it told, and is forgotten as it always was.
     * <p>
     * Asked by a death that opens no case as well as by one that does. A fight outlives a death
     * that opens none, and the dead player's old exchanges held in it told nobody of the next blow
     * on them.
     */
    public void forget(@NotNull UUID deceased) {
        Objects.requireNonNull(deceased, "deceased");
        forgetExchangesOf(deceased);
        // A notice told with lives of a player's attack is kept: their pet's fight may carry the life it
        // names on into the next, and the prune lets it go once nothing can (FightPrune.stillReadableNotices). One
        // of a pet's attack goes with the pet; one stored before lives were kept, as it always did.
        boolean aPlayer = presentLives.containsKey(deceased);
        stepInNotices.removeIf(notice -> deceased.equals(notice.attacker()) && (notice.lives().isEmpty() || !aPlayer)
                || notice.lives().isEmpty() && deceased.equals(notice.bystander()));
        noticesByExchange.clear();
        stepInNotices.forEach(this::index);
    }

    private void forgetExchangesOf(@NotNull UUID player) {
        exchangedPairs.removeIf(pair -> pair.first().equals(player) || pair.second().equals(player));
    }

    /**
     * The fight that goes on after somebody has died in it, or empty when nobody in it but the
     * deceased was ever hit and nobody it holds a notice for may step in for them.
     * <p>
     * A death takes the fight with it, as its case's record. Everybody else in a brawl was then in
     * no fight at all: out of combat on the spot, and the next blow between two of them read as the
     * first, whoever had really started it. And what the deceased had done to the others went with
     * them: somebody who beat a player to their last heart and then died was not named when a
     * creature finished that player.
     * <p>
     * So the fight carries on here, the killing blow included. The rules read each death from
     * after the victim's earlier one, and the blow is what tells them where that is. Call it once
     * the killing blow is stamped.
     * <p>
     * It carries on without the hits nobody can read any more ({@link FightPrune#hits}). Carried
     * whole, a brawl that went on through many deaths held every hit since its first punch, and
     * stored all of it again with each case.
     * <p>
     * The hits are copies with ids of their own. A hit is stored once, under the case whose fight
     * it was in, and the same hit in two fights would be stored under whichever case was saved
     * first.
     * <p>
     * The deceased starts afresh with everybody: no exchange with them is remembered and no notice
     * about them is kept, so the next blow on them or by them is told as a first blow.
     *
     * @param stepInOutlivesTheDefended whether somebody told they may defend the deceased may still
     *                                  step in once they are dead: defending others is on, and the
     *                                  grace after the killing is longer than nothing. When not, a
     *                                  notice keeps no fight going.
     */
    public @NotNull Optional<FightDtoImp> carriedOnAfter(@NotNull UUID deceased, boolean stepInOutlivesTheDefended) {
        // A side, not who was there: a hit on somebody's wolf is a hit on them.
        boolean somebodyElseWasHit = attacks.stream().anyMatch(attack ->
                !deceased.equals(attack.answeringVictim()) && !deceased.equals(attack.victimUniqueIdentifier()));
        FightPrune prune = prune();
        // Somebody told they may defend the deceased may still step in against their killer, for a
        // grace after the death: that needs the notice, the killing blow and the blows before it.
        boolean somebodyMayStillDefendThem = stepInOutlivesTheDefended && prune.notices().stream()
                .anyMatch(notice -> deceased.equals(notice.victim()) && notice.lives().isPresent());
        if (!somebodyElseWasHit && !somebodyMayStillDefendThem) {
            return Optional.empty();
        }
        return Optional.of(goneOnAfter(deceased, prune.hits().stream().map(AttackRowMapper::copy).toList(), UUID.randomUUID(), prune));
    }

    /**
     * The fight that goes on after a death in it that opens no case: the same fight, the same hits,
     * without the ones nobody can read any more ({@link FightPrune#hits}), and with the dead player
     * starting afresh with everybody. Kept whole, a fight whose deaths open no case - an arena, a
     * world that makes no cases, a killer the kill limit stops - held every hit it ever saw.
     * <p>
     * The hits are not copied: no case took this fight, so none of them is stored yet. Call it
     * once the killing blow is stamped, and put the fight it gives in the place of this one.
     */
    public @NotNull FightDtoImp goneOnAfterADeathThatOpensNoCase(@NotNull UUID deceased) {
        FightPrune prune = prune();
        return goneOnAfter(deceased, prune.hits(), fightUniqueIdentifier, prune);
    }

    private @NotNull FightDtoImp goneOnAfter(@NotNull UUID deceased, @NotNull List<AttackDto> kept, @NotNull UUID fightId,
                                             @NotNull FightPrune prune) {
        FightDtoImp next = new FightDtoImp(fightStart, fightEnd, kept, involvedPlayers, fightId);
        // What the fight knows of lives goes on with it, not read again off the hits it kept.
        presentLives.forEach((player, life) -> next.presentLives.merge(player, life, Math::max));
        next.lifeEnds.clear();
        lifeEnds.forEach((life, at) -> {
            if (prune.holdsTheEndAt(at)) {
                next.lifeEnds.put(life, at);
            }
        });
        // Which pairs have exchanged is read again by the lives it holds: replayed by the hits alone in
        // the constructor, a death it holds no blow for - their own TNT - was undone.
        next.replayExchanges();
        prune.notices().forEach(next::addStepInNotice);
        next.forget(deceased);
        // As active as it was, the killing included: everybody in it was in a fight a moment ago.
        next.lastActivityAtEpochMs = lastActivityAtEpochMs;
        return next;
    }

    /** This fight's prune, worked out now: what of it a rule can still read. */
    private @NotNull FightPrune prune() {
        return new FightPrune(attacks, presentLives, lifeEnds, stepInNotices);
    }

    /** Replays which pairs have exchanged by the lives this fight holds, as the constructor does by its hits. */
    private void replayExchanges() {
        exchangedPairs.clear();
        attacks.forEach(attack -> {
            recordExchangedPair(attack, isOfPresentLives(attack));
            if (attack.wasLethal() && attack.wasHit()) {
                forgetExchangesOf(attack.victimUniqueIdentifier());
            }
        });
    }


    /** Two player ids, equal regardless of which one is named first. */
    private record UnorderedPair(@NotNull UUID first, @NotNull UUID second) {
        static @NotNull UnorderedPair of(@NotNull UUID a, @NotNull UUID b) {
            return a.compareTo(b) <= 0 ? new UnorderedPair(a, b) : new UnorderedPair(b, a);
        }
    }

    /**
     * When this fight last saw a hit, in wall-clock epoch milliseconds. Routing measures staleness
     * against this and nothing else.
     */
    public long lastActivityAtEpochMs() {
        return lastActivityAtEpochMs;
    }

    /**
     * Where this fight's most recent hit landed, or empty while it has seen none. Routing measures
     * how far away an incoming attack is against this and nothing else.
     */
    public @NotNull Optional<LocationDto> lastAttackLocation() {
        return Optional.ofNullable(lastAttackLocation);
    }

    /**
     * Adds an involved player UUID to this fight.
     */
    public void addInvolvedPlayer(@NotNull UUID playerId) {
        Objects.requireNonNull(playerId, "playerId");
        this.involvedPlayers.add(playerId);
    }

    /**
     * Sets the end timestamp of the fight (used to close an ongoing fight).
     */
    public void setFightEnd(@NotNull TimestampDto end) {
        this.fightEnd = Objects.requireNonNull(end, "end");
    }

    @Override
    public @NotNull TimestampDto fightStart() {
        return fightStart;
    }

    @Override
    public @NotNull TimestampDto fightEnd() {
        return fightEnd;
    }

    @Override
    public @NotNull Collection<AttackDto> attacks() {
        return Collections.unmodifiableList(attacks);
    }

    @Override
    public @NotNull DamageManager damageManager() {
        return damageManager;
    }

    @Override
    public @NotNull Collection<UUID> involvedPlayers() {
        return Collections.unmodifiableSet(involvedPlayers);
    }

    @Override
    public @NotNull UUID fightUniqueIdentifier() {
        return fightUniqueIdentifier;
    }
}
