package com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.Lawfulness;
import org.bukkit.Location;
import org.bukkit.World;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;
import java.util.UUID;
import java.util.function.BiPredicate;
import java.util.function.Predicate;

/**
 * Whether killing somebody here would be a crime: the one question behind whether a death opens a
 * case, whether the kill limit may block a hit, and whether players are told they may defend
 * themselves or somebody else.
 * <p>
 * Asked in one place so those three cannot drift apart. Asked separately, each with its own list of
 * exceptions, the notices promised "no wanted point" in worlds that never open a case at all.
 * <p>
 * Killing is not a crime, and {@link #judge} says which of these is why:
 * <ul>
 *     <li>in a world outside the investigation worlds - lobbies, minigame worlds ({@link Lawfulness#PLACE});</li>
 *     <li>between two duellists, and only between them ({@link Lawfulness#DUEL});</li>
 *     <li>when the victim consented to being killed - read from the victim alone, because consent is
 *         theirs to give and nobody else's to need ({@link Lawfulness#CONSENT});</li>
 *     <li>where a region switches murder cases off - judged where the victim is, so a fight that
 *         spills out of an arena is a crime outside it ({@link Lawfulness#PLACE}).</li>
 * </ul>
 * A duel is asked before consent: it is the one reason that keeps a hit from opening an exchange,
 * so where both hold, the stricter one is kept. A region that makes no case is asked before consent:
 * the fight notices are silent only for the place, and in such a region nothing is a crime to
 * promise anything about, whoever consented.
 * What else a death checks before opening a case - a suicide, a pet put down by its owner, nobody to
 * blame - is about that one death rather than about where and between whom fighting is a crime, and
 * stays with the death.
 */
public final class CrimeScope {

    private final @NotNull Predicate<World> investigationWorld;
    private final @NotNull Predicate<UUID> consentedToBeingKilled;
    private final @NotNull BiPredicate<UUID, UUID> duelling;
    private final @NotNull Predicate<Location> regionOpensCases;

    /**
     * @param investigationWorld     whether a world makes cases; should answer yes while its config is
     *                               still loading, so a booting server swallows no real death
     * @param consentedToBeingKilled whether a player consented to being killed
     * @param duelling               whether two players are duelling each other
     * @param regionOpensCases       whether the regions at a location leave murder cases on
     */
    public CrimeScope(
            @NotNull Predicate<World> investigationWorld,
            @NotNull Predicate<UUID> consentedToBeingKilled,
            @NotNull BiPredicate<UUID, UUID> duelling,
            @NotNull Predicate<Location> regionOpensCases) {
        this.investigationWorld = Objects.requireNonNull(investigationWorld, "investigationWorld");
        this.consentedToBeingKilled = Objects.requireNonNull(consentedToBeingKilled, "consentedToBeingKilled");
        this.duelling = Objects.requireNonNull(duelling, "duelling");
        this.regionOpensCases = Objects.requireNonNull(regionOpensCases, "regionOpensCases");
    }

    /**
     * The region is asked last: it is the one answer that costs a WorldGuard query.
     *
     * @param victim the player or pet who would die
     * @param killer the player who would kill them
     * @param where  where the victim is
     */
    public boolean isCrime(@NotNull UUID victim, @NotNull UUID killer, @NotNull Location where) {
        return isCrime(victim, victim, killer, where);
    }

    /**
     * As {@link #isCrime(UUID, UUID, Location)}, for a victim who may be somebody's pet.
     * <p>
     * Consent is asked of whoever would die, because it is theirs to give. A duel is asked of whose
     * side they are on: two duellists agreed to fight each other, and a wolf either of them brought
     * is part of that fight.
     *
     * @param victim     the player or pet who would die
     * @param victimSide the victim, or the owner of the pet
     * @param killer     the player who answers for the killing
     * @param where      where the victim is
     */
    public boolean isCrime(@NotNull UUID victim, @NotNull UUID victimSide, @NotNull UUID killer, @NotNull Location where) {
        return inScope(victim, where) && !duelling.test(victimSide, killer) && regionOpensCases.test(where);
    }

    /**
     * Why killing would be no crime here, or that it would be one: the world, then a duel, then the
     * region, then consent. The region is the one answer that costs a WorldGuard query: a duel's hit
     * does not ask it, and {@link #isCrime} asks it only where no earlier exemption answers. A hit on
     * somebody who consented asks it here, since only the region tells a place that makes no case from
     * consent; that is the query every hit on somebody who did not consent makes as well.
     *
     * @param victim     the player or pet who would die
     * @param victimSide the victim, or the owner of the pet
     * @param killer     the player who answers for the killing
     * @param where      where the victim is
     */
    public @NotNull Lawfulness judge(@NotNull UUID victim, @NotNull UUID victimSide, @NotNull UUID killer, @NotNull Location where) {
        World world = where.getWorld();
        if (world != null && !investigationWorld.test(world)) {
            return Lawfulness.PLACE;
        }
        if (duelling.test(victimSide, killer)) {
            return Lawfulness.DUEL;
        }
        if (!regionOpensCases.test(where)) {
            return Lawfulness.PLACE;
        }
        return consentedToBeingKilled.test(victim) ? Lawfulness.CONSENT : Lawfulness.CRIME;
    }

    /**
     * As {@link #judge}, with any duel between the two set aside: what killing a player would be once
     * a duel the death ends is over. A duel hides every other reason, so a dead duellist who consented,
     * or who died where the region makes no case, is still no crime to kill once it ends.
     *
     * @param victim the player who would die
     * @param where  where the victim is
     */
    public @NotNull Lawfulness judgeOnceTheDuelEnds(@NotNull UUID victim, @NotNull Location where) {
        World world = where.getWorld();
        if (world != null && !investigationWorld.test(world)) {
            return Lawfulness.PLACE;
        }
        if (!regionOpensCases.test(where)) {
            return Lawfulness.PLACE;
        }
        return consentedToBeingKilled.test(victim) ? Lawfulness.CONSENT : Lawfulness.CRIME;
    }

    /**
     * As {@link #isCrime(UUID, UUID, UUID, Location)}, for a death no player answers for: there is
     * nobody for the victim to have been duelling.
     */
    public boolean isCrimeWithNoKiller(@NotNull UUID victim, @NotNull Location where) {
        return inScope(victim, where) && regionOpensCases.test(where);
    }

    /** The world and the victim's consent, asked first and in this order whoever the killer is. */
    private boolean inScope(@NotNull UUID victim, @NotNull Location where) {
        World world = where.getWorld();
        if (world != null && !investigationWorld.test(world)) {
            return false;
        }
        return !consentedToBeingKilled.test(victim);
    }
}
