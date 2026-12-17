package com.minecraftcitiesnetwork.homelandsecurity.record.audit;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.FightDto;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.Openers;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.FightDtoImp;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution.AttributionRule;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution.CaseAttribution;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution.SelfDefenceResolver;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiPredicate;
import java.util.function.ToIntFunction;

/**
 * Judges a stored case again, and says which wanted points no longer hold.
 * <p>
 * A case does not store who it names: that is worked out from its hits on every load. A wanted
 * point is stored, though, and stays on a player's record after the code that put it there has
 * been corrected. This finds those points, so they can be voided.
 * <p>
 * Each point is judged by the rule it was filed under, which the point carries. A server tunes the
 * rule, and a point filed under the old numbers is not wrong because the numbers have changed: it
 * is wrong only if the code, run again with those numbers, no longer charges it.
 * <p>
 * It reads only what the case stored. A case opened by something the hits never recorded - a duel
 * before a gun's killer was read, a creature's blow before those were written - looks the same as
 * a real one here.
 */
public final class CaseAudit {

    private CaseAudit() {
    }

    /** What to do about a case. */
    public enum Action {
        /** The rule names nobody for the death, and nobody charged is still held to it. The whole case goes. */
        VOID_CASE,
        /** Somebody is still held to it, and not everyone charged. Their points go. */
        VOID_CHARGES
    }

    /**
     * @param action  what to do
     * @param cleared the charged players no longer held to it
     */
    public record Finding(@NotNull Action action, @NotNull Set<UUID> cleared) {
    }

    /**
     * The finding that holds however the hits inside one second are ordered.
     * <p>
     * A hit's time is stored to the second, and a case stored before the order was kept has several
     * hits in one with nothing to say which came first. Who struck first can then read either way,
     * and a player must not be cleared, or a case voided, on the way the database happened to
     * return its rows. So the case is judged five times: as loaded, with the deceased's own blows
     * last in each second and with them first - the two orders that most hurt and most help a
     * claim of defence - and with each second's deaths first and last. A blow in the same second
     * as its striker's own death may be of the life that ended or of the next, and an exchange
     * begins after whichever of two players last died, so the place of a death in its second can
     * decide who struck first. Only what all five agree on is found.
     * <p>
     * A case stored with its order is judged the same way. That is stricter than it needs to be,
     * and can only leave a point standing, never take one off.
     *
     * @param fight   the fight the case stored
     * @param victim  the deceased
     * @param charged each player with a wanted point on record for this case, and the rule that
     *                point was filed under - the rule as it stands for a point that carries none
     * @param current the rule as it stands, which says whether the case still names anybody
     * @return what no longer holds, or empty when the case stands or nothing about it is firm
     */
    public static @NotNull Optional<Finding> judge(
            @NotNull FightDto fight,
            @NotNull UUID victim,
            @NotNull Map<UUID, AttributionRule> charged,
            @NotNull AttributionRule current
    ) {
        Optional<Finding> asLoaded = judgeAsOrdered(fight, victim, charged, current);
        if (asLoaded.isEmpty()) {
            return Optional.empty();
        }
        Openers openers = Openers.of(fight.attacks());
        List<ToIntFunction<AttackDto>> placesInASecond = List.of(
                attack -> SelfDefenceResolver.byTheDeceased(attack, victim, openers) ? 1 : 0,
                attack -> SelfDefenceResolver.byTheDeceased(attack, victim, openers) ? 0 : 1,
                attack -> isADeath(attack) ? 0 : 1,
                attack -> isADeath(attack) ? 1 : 0);
        List<Finding> all = new ArrayList<>(List.of(asLoaded.get()));
        for (ToIntFunction<AttackDto> placeInASecond : placesInASecond) {
            Optional<Finding> reordered = judgeAsOrdered(tiesOrdered(fight, placeInASecond), victim, charged, current);
            if (reordered.isEmpty()) {
                return Optional.empty();
            }
            all.add(reordered.get());
        }

        if (all.stream().allMatch(finding -> finding.action() == Action.VOID_CASE)) {
            return asLoaded;
        }

        Set<UUID> cleared = new LinkedHashSet<>(asLoaded.get().cleared());
        all.forEach(finding -> cleared.retainAll(finding.cleared()));
        return cleared.isEmpty()
                ? Optional.empty()
                : Optional.of(new Finding(Action.VOID_CHARGES, Set.copyOf(cleared)));
    }

    /**
     * As {@link #judge(FightDto, UUID, Map, AttributionRule)}, and then a second look at each point
     * still held: a player the second look clears is cleared too. The second look is the audit's
     * reading of a case together with the cases just before it ({@link SplitCases}).
     *
     * @param secondLook whether a player, by the rule their point was filed under, is cleared on a second look
     */
    public static @NotNull Optional<Finding> judge(
            @NotNull FightDto fight,
            @NotNull UUID victim,
            @NotNull Map<UUID, AttributionRule> charged,
            @NotNull AttributionRule current,
            @NotNull BiPredicate<UUID, AttributionRule> secondLook
    ) {
        Optional<Finding> first = judge(fight, victim, charged, current);
        if (first.filter(finding -> finding.action() == Action.VOID_CASE).isPresent()) {
            return first;
        }
        Set<UUID> cleared = new LinkedHashSet<>(first.map(Finding::cleared).orElse(Set.of()));
        charged.forEach((player, rule) -> {
            if (!cleared.contains(player) && secondLook.test(player, rule)) {
                cleared.add(player);
            }
        });
        return cleared.isEmpty()
                ? Optional.empty()
                : Optional.of(new Finding(Action.VOID_CHARGES, Set.copyOf(cleared)));
    }

    /** The finding for the fight exactly as its hits are ordered. */
    static @NotNull Optional<Finding> judgeAsOrdered(
            @NotNull FightDto fight,
            @NotNull UUID victim,
            @NotNull Map<UUID, AttributionRule> charged,
            @NotNull AttributionRule current
    ) {
        // A point is owed by somebody the rule names and does not clear as defending - the two
        // questions the award asks when a case is solved - under the rule that point was filed by.
        // Nearly every point of a case was filed under one rule, so who it names is worked out once
        // for each rule and not once for each player.
        Map<AttributionRule, Set<UUID>> namedUnder = new HashMap<>();
        Set<UUID> cleared = new LinkedHashSet<>();
        for (Map.Entry<UUID, AttributionRule> point : charged.entrySet()) {
            UUID player = point.getKey();
            AttributionRule rule = point.getValue();
            boolean held = namedUnder.computeIfAbsent(rule, by -> CaseAttribution.resolvePerpetratorIds(fight, victim, by))
                            .contains(player)
                    && !SelfDefenceResolver.wasDefending(fight, victim, player, rule);
            if (!held) {
                cleared.add(player);
            }
        }

        boolean somebodyHeld = cleared.size() < charged.size();
        if (!somebodyHeld && namedUnder.computeIfAbsent(current, by -> CaseAttribution.resolvePerpetratorIds(fight, victim, by))
                .isEmpty()) {
            return Optional.of(new Finding(Action.VOID_CASE, Set.copyOf(cleared)));
        }
        return cleared.isEmpty()
                ? Optional.empty()
                : Optional.of(new Finding(Action.VOID_CHARGES, Set.copyOf(cleared)));
    }

    /** Whether a hit was somebody's death: it landed, and killed them. */
    private static boolean isADeath(@NotNull AttackDto attack) {
        return attack.wasLethal() && attack.wasHit();
    }

    /**
     * The fight with each second's hits reordered by their place in it, lowest first; hits of the
     * same place keep the order they had.
     */
    private static @NotNull FightDto tiesOrdered(@NotNull FightDto fight, @NotNull ToIntFunction<AttackDto> placeInASecond) {
        List<AttackDto> attacks = new ArrayList<>(fight.attacks());
        Comparator<AttackDto> bySecond = Comparator.comparingLong(attack -> attack.timestamp().toEpochMilliUtc());
        attacks.sort(bySecond.thenComparingInt(placeInASecond));

        FightDtoImp reordered = new FightDtoImp(fight.fightStart(), fight.fightEnd(), attacks,
                fight.involvedPlayers(), fight.fightUniqueIdentifier());
        fight.stepInNotices().forEach(reordered::addStepInNotice);
        return reordered;
    }
}
