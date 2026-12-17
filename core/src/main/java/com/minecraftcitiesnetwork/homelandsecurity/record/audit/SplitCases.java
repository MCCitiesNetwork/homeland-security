package com.minecraftcitiesnetwork.homelandsecurity.record.audit;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.FightDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.LethalAttacks;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.ProjectileAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.WeaponAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution.AttributionRule;
import org.jetbrains.annotations.NotNull;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.NavigableMap;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * A second look at a case stored before 2.0.0, with the cases just before it.
 * <p>
 * Before 2.0.0 a fight was closed at every death, so a case holds only the hits after the last death
 * before it. What decides it can sit in the case of that death: the notice that told a bystander
 * they could step in, or the opening blow of somebody killed by harm their victim left behind. This
 * reads a case's <b>neighbours</b> - the cases whose death came no more than the window before its
 * first hit and no later than that hit, sharing a player with it - and clears a point on two checks,
 * each held to what is firm, since nothing orders hits in one second or across two cases.
 * <p>
 * It only clears. Loading a case judges it as it always did: this runs in the audit alone.
 */
public final class SplitCases {

    /** How long after its author's death harm that needs no living author - a burn, a shot, a fall - may still land. */
    static final long LEFT_BEHIND_MS = 8_000L;

    private SplitCases() {
    }

    /**
     * A stored case: its fight and its deceased.
     *
     * @param fight  the fight the case stored
     * @param victim the deceased
     */
    public record StoredCase(@NotNull FightDto fight, @NotNull UUID victim) {

        /** When the deceased's killing blow landed, on the hits' clock; empty for a case that holds none. */
        public @NotNull OptionalLong deathMs() {
            return killingBlow().map(blow -> OptionalLong.of(timeOf(blow))).orElseGet(OptionalLong::empty);
        }

        /** The blow that killed the deceased. */
        @NotNull Optional<AttackDto> killingBlow() {
            return LethalAttacks.lastLethalOn(fight, victim);
        }

        /** Whether the case was stored before 2.0.0: its killing blow says nothing of lives. */
        public boolean storedBeforeLives() {
            return killingBlow().map(blow -> blow.attackerLife().isEmpty()).orElse(false);
        }

        /** Every player on either end of one of its hits. */
        @NotNull Set<UUID> players() {
            return fight.attacks().stream()
                    .flatMap(attack -> Stream.concat(attack.answeringAttacker().stream(), Stream.of(attack.answeringVictim())))
                    .collect(Collectors.toSet());
        }

        private long firstHitMs() {
            return fight.attacks().stream().mapToLong(SplitCases::timeOf).min().orElse(Long.MAX_VALUE);
        }
    }

    /**
     * The cases by when their deceased died, for {@link #neighbours}.
     *
     * @param cases every case the audit reads
     * @return the cases, keyed by the time of their death; a case with no killing blow is left out
     */
    public static @NotNull NavigableMap<Long, List<StoredCase>> byDeath(@NotNull Collection<StoredCase> cases) {
        TreeMap<Long, List<StoredCase>> byDeath = new TreeMap<>();
        cases.forEach(one -> one.deathMs().ifPresent(at -> byDeath.merge(at, List.of(one),
                (had, added) -> Stream.concat(had.stream(), added.stream()).toList())));
        return byDeath;
    }

    /**
     * The cases just before this one: each death no more than {@code reachMs} before its first hit and
     * no later than its own, in a case that shares a player with it.
     *
     * @param one     the case judged
     * @param byDeath every case, from {@link #byDeath}
     * @param reachMs how far back a rule the case is judged by reaches: the longer of its window and
     *                its grace, of every rule in play
     * @return its neighbours, empty when it has no death
     */
    public static @NotNull List<StoredCase> neighbours(@NotNull StoredCase one, @NotNull NavigableMap<Long, List<StoredCase>> byDeath,
                                                       long reachMs) {
        OptionalLong death = one.deathMs();
        if (death.isEmpty()) {
            return List.of();
        }
        long from = Math.min(one.firstHitMs(), death.getAsLong()) - reachMs;
        Set<UUID> players = one.players();
        return byDeath.subMap(from, true, death.getAsLong(), true).values().stream()
                .flatMap(List::stream)
                .filter(other -> other != one)
                .filter(other -> other.players().stream().anyMatch(players::contains))
                .toList();
    }

    /**
     * How far back {@link #neighbours} looks for a case: as far as any rule in play reaches, a lull of
     * its window or a step-in its grace after the death before.
     *
     * @param rules   the rules the case's points are judged by
     * @param current the rule as it stands
     */
    public static long reach(@NotNull Collection<AttributionRule> rules, @NotNull AttributionRule current) {
        return Stream.concat(rules.stream(), Stream.of(current))
                .mapToLong(rule -> Math.max(rule.windowMs(), rule.stepInGraceMs()))
                .max()
                .orElse(current.windowMs());
    }

    /**
     * Whether a point the single case still holds is cleared, read together with the cases before it.
     *
     * @param one        the case the point was filed under, stored before 2.0.0
     * @param charged    the player the point is on
     * @param rule       the rule the point is judged by
     * @param neighbours the cases just before it, from {@link #neighbours}
     * @param byDeath    every case, from {@link #byDeath}, for whether the charged player died in between
     * @param hitsZone   the zone of the server that wrote the hits, whose local time they are stamped in
     * @return whether one of the two checks clears them
     */
    public static boolean cleared(@NotNull StoredCase one, @NotNull UUID charged, @NotNull AttributionRule rule,
                                  @NotNull List<StoredCase> neighbours, @NotNull NavigableMap<Long, List<StoredCase>> byDeath,
                                  @NotNull ZoneId hitsZone) {
        return one.storedBeforeLives()
                && neighbours.stream().anyMatch(before -> steppedIn(one, charged, rule, before, neighbours, byDeath, hitsZone)
                        || leftBehind(one, charged, before));
    }

    /**
     * The charged player was told, in the case before, that this case's deceased was attacking its
     * deceased; the deceased killed them; and the charged player's first blow on the deceased landed
     * after that death and within the grace of it, or while the exchange went on. Never where the rule
     * the point is judged by does not count defending somebody else, as the live rule does not. Never
     * where the bystander struck the deceased in an exchange between the two still going at that first
     * blow, in any of the neighbours, since the deceased's death before: they were already fighting the
     * one they stepped in against.
     */
    static boolean steppedIn(@NotNull StoredCase one, @NotNull UUID bystander, @NotNull AttributionRule rule, @NotNull StoredCase before,
                             @NotNull List<StoredCase> neighbours, @NotNull NavigableMap<Long, List<StoredCase>> byDeath,
                             @NotNull ZoneId hitsZone) {
        UUID attacker = one.victim();
        UUID defended = before.victim();
        if (!rule.defendOthers() || defended.equals(bystander) || defended.equals(attacker)) {
            return false;
        }
        Optional<AttackDto> death = before.killingBlow();
        if (death.isEmpty() || !answeredBy(death.get(), attacker) || death.get().wasLawful()) {
            return false;
        }
        OptionalLong firstBlowAnywhere = Stream.concat(before.fight().attacks().stream(), one.fight().attacks().stream())
                .filter(attack -> answeredBy(attack, bystander) && attack.answeringVictim().equals(attacker))
                .mapToLong(SplitCases::timeOf)
                .min();
        if (firstBlowAnywhere.isEmpty()) {
            return false;
        }
        // A notice proves the life it was told in: a bystander who died before they struck is not the one told.
        boolean told = before.fight().stepInNotices().stream()
                .filter(notice -> notice.attacker().equals(attacker) && notice.victim().equals(defended) && notice.bystander().equals(bystander))
                .anyMatch(notice -> !diedBetween(bystander, onTheHitsClock(notice.toldAtEpochMs(), hitsZone), firstBlowAnywhere.getAsLong(), byDeath));
        if (!told || !struckFirst(before.fight(), attacker, defended)) {
            return false;
        }
        List<AttackDto> all = Stream.concat(before.fight().attacks().stream(), one.fight().attacks().stream()).toList();
        if (all.stream().anyMatch(attack -> between(attack, bystander, defended))) {
            return false;
        }
        if (wasFightingThem(neighbours, bystander, attacker, firstBlowAnywhere.getAsLong(), rule.windowMs())) {
            return false;
        }
        List<AttackDto> earlier = before.fight().attacks().stream()
                .filter(attack -> between(attack, bystander, attacker))
                .toList();
        if (!earlier.isEmpty()) {
            return steppedInInTime(one, bystander, attacker, defended, before, earlier, death.get(), rule);
        }
        OptionalLong firstBlow = one.fight().attacks().stream()
                .filter(attack -> answeredBy(attack, bystander) && attack.answeringVictim().equals(attacker))
                .mapToLong(SplitCases::timeOf)
                .min();
        if (firstBlow.isEmpty()) {
            return false;
        }
        long steppedIn = firstBlow.getAsLong();
        boolean struckThemFirst = one.fight().attacks().stream()
                .anyMatch(attack -> answeredBy(attack, attacker) && attack.answeringVictim().equals(bystander)
                        && second(timeOf(attack)) <= second(steppedIn));
        long afterTheDeath = second(steppedIn) - second(timeOf(death.get()));
        // At the grace itself, as the live rule clears it: both read the same whole seconds.
        return !struckThemFirst && afterTheDeath >= 1 && afterTheDeath * 1_000L <= rule.stepInGraceMs();
    }

    /**
     * The bystander's first blow on the attacker landed in the case before, while the attacker was
     * still attacking the person defended: after the attacker's first blow on them, before their
     * death, each in a second of its own, with no blow of the attacker's on the bystander before it.
     * The fight between the two then went on into this case with no lull longer than the window.
     */
    private static boolean steppedInInTime(@NotNull StoredCase one, @NotNull UUID bystander, @NotNull UUID attacker,
                                           @NotNull UUID defended, @NotNull StoredCase before, @NotNull List<AttackDto> earlier,
                                           @NotNull AttackDto death, @NotNull AttributionRule rule) {
        OptionalLong steppedIn = earlier.stream()
                .filter(attack -> answeredBy(attack, bystander))
                .mapToLong(attack -> second(timeOf(attack)))
                .min();
        OptionalLong attackerOnThem = earlier.stream()
                .filter(attack -> answeredBy(attack, attacker))
                .mapToLong(attack -> second(timeOf(attack)))
                .min();
        OptionalLong attackOnDefended = before.fight().attacks().stream()
                .filter(attack -> answeredBy(attack, attacker) && attack.answeringVictim().equals(defended))
                .mapToLong(attack -> second(timeOf(attack)))
                .min();
        if (steppedIn.isEmpty() || attackOnDefended.isEmpty()
                || attackerOnThem.isPresent() && attackerOnThem.getAsLong() <= steppedIn.getAsLong()
                || steppedIn.getAsLong() <= attackOnDefended.getAsLong()
                || steppedIn.getAsLong() >= second(timeOf(death))) {
            return false;
        }
        long lastThere = earlier.stream().mapToLong(attack -> second(timeOf(attack))).max().orElseThrow();
        OptionalLong firstHere = one.fight().attacks().stream()
                .filter(attack -> between(attack, bystander, attacker))
                .mapToLong(attack -> second(timeOf(attack)))
                .min();
        return firstHere.isPresent() && (firstHere.getAsLong() - lastThere) * 1_000L <= rule.windowMs();
    }

    /**
     * The charged player died in the case before, at the hand of this case's deceased, who struck
     * them first there; and every blow of theirs on the deceased here is harm they left behind.
     */
    static boolean leftBehind(@NotNull StoredCase one, @NotNull UUID charged, @NotNull StoredCase before) {
        UUID deceased = one.victim();
        if (!before.victim().equals(charged)) {
            return false;
        }
        Optional<AttackDto> theirDeath = before.killingBlow();
        if (theirDeath.isEmpty() || !answeredBy(theirDeath.get(), deceased) || theirDeath.get().wasLawful()
                || !struckFirst(before.fight(), deceased, charged)) {
            return false;
        }
        long died = second(timeOf(theirDeath.get()));
        List<AttackDto> blows = one.fight().attacks().stream()
                .filter(attack -> answeredBy(attack, charged) && attack.answeringVictim().equals(deceased))
                .toList();
        return !blows.isEmpty() && blows.stream().allMatch(blow -> leftBehindBy(blow, died));
    }

    /**
     * Whether a player has a death on record from the second of one time to the second of another,
     * either end included, since nothing orders two things in one second.
     */
    private static boolean diedBetween(@NotNull UUID player, long fromMs, long toMs, @NotNull NavigableMap<Long, List<StoredCase>> byDeath) {
        long from = second(fromMs) * 1_000L;
        long to = second(toMs) * 1_000L + 999L;
        return from <= to && byDeath.subMap(from, true, to, true).values().stream()
                .flatMap(List::stream)
                .anyMatch(other -> other.victim().equals(player));
    }

    /**
     * A notice's time, written on the real clock, on the clock a hit is written on: the local
     * wall-clock time read as UTC.
     */
    private static long onTheHitsClock(long epochMs, @NotNull ZoneId hitsZone) {
        return LocalDateTime.ofInstant(Instant.ofEpochMilli(epochMs), hitsZone).toInstant(ZoneOffset.UTC).toEpochMilli();
    }

    /** Whether a blow could have been left behind by somebody who died in the given second. */
    private static boolean leftBehindBy(@NotNull AttackDto blow, long diedSecond) {
        long after = second(timeOf(blow)) - diedSecond;
        boolean dealtByHand = blow instanceof WeaponAttackDto && !(blow instanceof ProjectileAttackDto);
        return after >= 0 && (after <= 1 || !dealtByHand && after * 1_000L <= LEFT_BEHIND_MS);
    }

    /**
     * Whether the first of the two to strike the other was this one, in a second before any blow of
     * the other's on them.
     */
    private static boolean struckFirst(@NotNull FightDto fight, @NotNull UUID striker, @NotNull UUID struck) {
        OptionalLong theirs = fight.attacks().stream()
                .filter(attack -> answeredBy(attack, striker) && attack.answeringVictim().equals(struck))
                .mapToLong(attack -> second(timeOf(attack)))
                .min();
        OptionalLong back = fight.attacks().stream()
                .filter(attack -> answeredBy(attack, struck) && attack.answeringVictim().equals(striker))
                .mapToLong(attack -> second(timeOf(attack)))
                .min();
        return theirs.isPresent() && (back.isEmpty() || theirs.getAsLong() < back.getAsLong());
    }

    /**
     * Whether the bystander struck the attacker in the exchange between the two that was still going
     * when their first blow landed: walked back from it over the blows between them, in every case,
     * while no lull is longer than the window, as the live rule walks an exchange back. The attacker's
     * death ends the exchange, as the live rule starts it after the deceased's death before, so the
     * walk stops there: the hits of the case of that death came before it, since a fight then closed at
     * every death, and so did those of an earlier second. The bystander's own death ends nothing: what
     * they did before they died still counts.
     */
    private static boolean wasFightingThem(@NotNull List<StoredCase> cases, @NotNull UUID bystander, @NotNull UUID attacker,
                                           long firstBlow, long windowMs) {
        List<StoredCase> attackersDeaths = cases.stream()
                .filter(other -> other.victim().equals(attacker))
                .filter(other -> other.deathMs().orElse(Long.MAX_VALUE) < firstBlow)
                .toList();
        long sinceSecond = attackersDeaths.stream()
                .mapToLong(other -> second(other.deathMs().orElseThrow()))
                .max()
                .orElse(Long.MIN_VALUE);
        List<AttackDto> earlier = cases.stream()
                .filter(other -> !attackersDeaths.contains(other))
                .flatMap(other -> other.fight().attacks().stream())
                .filter(attack -> between(attack, bystander, attacker) && timeOf(attack) < firstBlow
                        && second(timeOf(attack)) >= sinceSecond)
                .sorted(Comparator.comparingLong(SplitCases::timeOf).reversed())
                .toList();
        long reachedBack = firstBlow;
        for (AttackDto attack : earlier) {
            if (reachedBack - timeOf(attack) > windowMs) {
                return false;
            }
            if (answeredBy(attack, bystander)) {
                return true;
            }
            reachedBack = timeOf(attack);
        }
        return false;
    }

    private static boolean between(@NotNull AttackDto attack, @NotNull UUID one, @NotNull UUID other) {
        return answeredBy(attack, one) && attack.answeringVictim().equals(other)
                || answeredBy(attack, other) && attack.answeringVictim().equals(one);
    }

    private static boolean answeredBy(@NotNull AttackDto attack, @NotNull UUID player) {
        return attack.answeringAttacker().filter(player::equals).isPresent();
    }

    private static long timeOf(@NotNull AttackDto attack) {
        return attack.timestamp().toEpochMilliUtc();
    }

    private static long second(long epochMs) {
        return Math.floorDiv(epochMs, 1_000L);
    }
}
