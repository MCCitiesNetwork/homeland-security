package net.democracycraft.homelandSecurity.internal.data.damage;

import net.democracycraft.homelandSecurity.api.data.TimestampDto;
import net.democracycraft.homelandSecurity.api.data.damage.DamageDto;
import net.democracycraft.homelandSecurity.api.data.damage.FightDto;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.DamageManager;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.management.DamageManagerImp;
import org.jetbrains.annotations.NotNull;

import java.util.*;

/**
 * Represents a combat sequence between one or more attackers and a victim.
 * <p>
 * This implementation is intentionally mutable to allow an "ongoing fight" to be accumulated
 * and then closed by setting the end timestamp. Public getters still expose read-only views.
 */
public class FightDtoImp implements FightDto {

    private final TimestampDto fightStart;
    private TimestampDto fightEnd;
    private final List<DamageDto> attacks;
    private final DamageManager damageManager;
    private final Set<UUID> involvedPlayers;
    private final UUID fightUniqueIdentifier;

    public FightDtoImp(@NotNull TimestampDto fightStart,
                       @NotNull TimestampDto fightEnd,
                       @NotNull Collection<DamageDto> attacks,
                       @NotNull Collection<UUID> involvedPlayers,
                       @NotNull UUID fightUniqueIdentifier) {
        this.fightStart = Objects.requireNonNull(fightStart, "fightStart");
        this.fightEnd = Objects.requireNonNull(fightEnd, "fightEnd");
        this.attacks = new ArrayList<>(Objects.requireNonNull(attacks, "attacks"));
        this.damageManager = new DamageManagerImp();
        for (DamageDto attack : this.attacks) {
            this.damageManager.addDamage(attack);
        }
        this.involvedPlayers = new HashSet<>(Objects.requireNonNull(involvedPlayers, "involvedPlayers"));
        this.fightUniqueIdentifier = Objects.requireNonNull(fightUniqueIdentifier, "fightUniqueIdentifier");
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
    public void addAttack(@NotNull DamageDto damageDto) {
        Objects.requireNonNull(damageDto, "damageDto");
        this.attacks.add(damageDto);
        this.damageManager.addDamage(damageDto);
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
    public @NotNull Collection<DamageDto> getAttacks() {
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
