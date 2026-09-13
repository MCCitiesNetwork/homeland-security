package net.democracycraft.homelandSecurity.internal.data.damage;

import net.democracycraft.homelandSecurity.api.data.LocationDto;
import net.democracycraft.homelandSecurity.api.data.TimestampDto;
import net.democracycraft.homelandSecurity.api.data.damage.AttackDto;
import net.democracycraft.homelandSecurity.api.data.damage.AttackerAttackDto;
import net.democracycraft.homelandSecurity.api.data.damage.FightDto;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.DamageManager;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.management.DamageManagerImp;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.*;

/**
 * Represents a combat sequence between one or more attackers and a victim.
 * <p>
 * This implementation is intentionally mutable to allow an "ongoing fight" to be accumulated
 * and then closed by setting the end timestamp. Public getters still expose read-only views.
 */
@SuppressWarnings("serial")
public class FightDtoImp implements FightDto {

    private final TimestampDto fightStart;
    private TimestampDto fightEnd;
    private final List<AttackDto> attacks;
    private final DamageManager damageManager;
    private final Set<UUID> involvedPlayers;
    private final UUID fightUniqueIdentifier;

    /**
     * Every attacker/victim pair that has exchanged an attack (a hit or a miss) so far, unordered.
     * Kept alongside {@link #attacks} rather than derived from it on demand: routing asks "have these
     * two ever come at each other" on every single attack this fight ever sees, including every shot
     * of a gunfight, and a large brawl can carry far more attacks than a duel does - a scan over the
     * whole list for each new pair would grow with it.
     */
    private final Set<UnorderedPair> exchangedPairs = new HashSet<>();

    /**
     * When this fight last saw a hit, on the wall clock ({@link System#currentTimeMillis()}).
     * <p>
     * Kept apart from the attack timestamps on purpose: staleness is measured against the wall
     * clock, so it has to be stamped by the wall clock. {@link TimestampDto#toEpochMilliUtc()}
     * cannot be compared against it - it reads local wall-clock fields as if they were UTC, so on
     * any server not running UTC it is off by the zone offset, which once made every fight look
     * hours idle and got it evicted on the very next hit.
     */
    private volatile long lastActivityAtEpochMs = System.currentTimeMillis();

    /**
     * Where this fight's most recent hit landed, or null while it has seen none.
     * <p>
     * Routing needs somewhere to measure from. Participation alone chains fights across the map:
     * A brawls with B, B walks two thousand blocks and is hit by C, and C's later murder is filed
     * into A's brawl because C is now "in" it. A fight follows the people in it - each hit only has
     * to be near the last one - but it no longer teleports.
     */
    private volatile LocationDto lastAttackLocation;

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
        for (AttackDto attack : this.attacks) {
            this.damageManager.addDamage(attack);
            recordExchangedPair(attack);
        }
        this.involvedPlayers = new HashSet<>(Objects.requireNonNull(involvedPlayers, "involvedPlayers"));
        this.fightUniqueIdentifier = Objects.requireNonNull(fightUniqueIdentifier, "fightUniqueIdentifier");
        this.lastAttackLocation = this.attacks.isEmpty()
                ? null
                : this.attacks.get(this.attacks.size() - 1).getLocation();
    }

    /**
     * Creates a new fight with empty attacks and involved players, starting now.
     */
    public static @NotNull FightDtoImp start(@NotNull TimestampDto start, @NotNull UUID fightId) {
        return new FightDtoImp(start, start, Collections.emptyList(), Collections.emptyList(), fightId);
    }

    /**
     * Adds a new damage entry to this fight.
     */
    public void addAttack(@NotNull AttackDto attackDto) {
        Objects.requireNonNull(attackDto, "damageDto");
        this.attacks.add(attackDto);
        this.damageManager.addDamage(attackDto);
        recordExchangedPair(attackDto);
        this.lastActivityAtEpochMs = System.currentTimeMillis();
        this.lastAttackLocation = attackDto.getLocation();
    }

    /**
     * Whether this attacker and victim have exchanged an attack before, either direction, hit or
     * miss - an O(1) lookup against {@link #exchangedPairs} rather than a scan of every attack this
     * fight has ever recorded.
     */
    public boolean hasExchanged(@NotNull UUID attackerId, @NotNull UUID victimId) {
        return exchangedPairs.contains(UnorderedPair.of(attackerId, victimId));
    }

    private void recordExchangedPair(@NotNull AttackDto attackDto) {
        if (attackDto instanceof AttackerAttackDto attackerAttack) {
            UUID attackerId = attackerAttack.getAttackerUniqueIdentifier();
            UUID victimId = attackDto.getVictimUniqueIdentifier();
            if (!attackerId.equals(victimId)) {
                exchangedPairs.add(UnorderedPair.of(attackerId, victimId));
            }
        }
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
    public long getLastActivityAtEpochMs() {
        return lastActivityAtEpochMs;
    }

    /**
     * Where this fight's most recent hit landed, or null while it has seen none. Routing measures
     * how far away an incoming attack is against this and nothing else.
     */
    public @Nullable LocationDto getLastAttackLocation() {
        return lastAttackLocation;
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
    public @NotNull TimestampDto getFightStart() {
        return fightStart;
    }

    @Override
    public @NotNull TimestampDto getFightEnd() {
        return fightEnd;
    }

    @Override
    public @NotNull Collection<AttackDto> getAttacks() {
        return Collections.unmodifiableList(attacks);
    }

    @Override
    public @NotNull DamageManager getDamageManager() {
        return damageManager;
    }

    @Override
    public @NotNull Collection<UUID> getInvolvedPlayers() {
        return Collections.unmodifiableSet(involvedPlayers);
    }

    @Override
    public @NotNull UUID getFightUniqueIdentifier() {
        return fightUniqueIdentifier;
    }
}
