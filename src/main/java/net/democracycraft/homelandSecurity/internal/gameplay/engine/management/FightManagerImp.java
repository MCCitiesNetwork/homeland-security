package net.democracycraft.homelandSecurity.internal.gameplay.engine.management;

import net.democracycraft.homelandSecurity.api.data.damage.AttackerAttackDto;
import net.democracycraft.homelandSecurity.api.data.damage.AttackDto;
import net.democracycraft.homelandSecurity.api.data.damage.FightDto;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.FightManager;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Default {@link FightManager} implementation.
 */
public class FightManagerImp implements FightManager {

    private final Map<UUID, FightDto> byId = new ConcurrentHashMap<>();
    private final Map<UUID, Set<FightDto>> byVictim = new ConcurrentHashMap<>();
    private final Map<UUID, Set<FightDto>> byAttacker = new ConcurrentHashMap<>();

    @Override
    public @NotNull Collection<FightDto> getFights() {
        return Collections.unmodifiableCollection(new ArrayList<>(byId.values()));
    }

    @Override
    public @Nullable FightDto getFight(@NotNull UUID fightUniqueIdentifier) {
        Objects.requireNonNull(fightUniqueIdentifier, "fightUniqueIdentifier");
        return byId.get(fightUniqueIdentifier);
    }

    @Override
    public @NotNull Collection<FightDto> getFightsByVictim(@NotNull UUID victimUniqueIdentifier) {
        Objects.requireNonNull(victimUniqueIdentifier, "victimUniqueIdentifier");
        Set<FightDto> set = byVictim.get(victimUniqueIdentifier);
        if (set == null || set.isEmpty()) return Collections.emptyList();
        return Collections.unmodifiableCollection(new ArrayList<>(set));
    }

    @Override
    public @NotNull Collection<FightDto> getFightsByAttacker(@NotNull UUID attackerUniqueIdentifier) {
        Objects.requireNonNull(attackerUniqueIdentifier, "attackerUniqueIdentifier");
        Set<FightDto> set = byAttacker.get(attackerUniqueIdentifier);
        if (set == null || set.isEmpty()) return Collections.emptyList();
        return Collections.unmodifiableCollection(new ArrayList<>(set));
    }

    @Override
    public void addFight(@NotNull FightDto fight) {
        Objects.requireNonNull(fight, "fight");
        UUID id = Objects.requireNonNull(fight.getFightUniqueIdentifier(), "fight.getFightUniqueIdentifier()");

        FightDto previous = byId.put(id, fight);
        if (previous != null) {
            removeFromIndexes(previous);
        }

        for (UUID victimId : victimIds(fight)) {
            byVictim.computeIfAbsent(victimId, _ -> ConcurrentHashMap.newKeySet()).add(fight);
        }

        for (AttackerAttackDto ad : fight.getDamageManager().getDamagesByType(AttackerAttackDto.class)) {
            UUID attackerId = ad.getAttackerUniqueIdentifier();
            byAttacker.computeIfAbsent(attackerId, _ -> ConcurrentHashMap.newKeySet()).add(fight);
        }
    }

    @Override
    public void removeFight(@NotNull FightDto fight) {
        Objects.requireNonNull(fight, "fight");
        UUID id = fight.getFightUniqueIdentifier();

        FightDto current = byId.get(id);
        if (current == null) return;

        byId.remove(id);
        removeFromIndexes(current);
    }

    private void removeFromIndexes(@NotNull FightDto fight) {
        for (UUID victimId : victimIds(fight)) {
            Set<FightDto> set = byVictim.get(victimId);
            if (set != null) {
                set.remove(fight);
                if (set.isEmpty()) byVictim.remove(victimId);
            }
        }

        for (AttackerAttackDto ad : fight.getDamageManager().getDamagesByType(AttackerAttackDto.class)) {
            UUID attackerId = ad.getAttackerUniqueIdentifier();

            Set<FightDto> set = byAttacker.get(attackerId);
            if (set != null) {
                set.remove(fight);
                if (set.isEmpty()) byAttacker.remove(attackerId);
            }
        }
    }

    /**
     * Every entity that took a hit in this fight.
     * <p>
     * A fight has no single victim: it accumulates every attack between its participants, so anyone
     * who was hit can be the one who ends up dead. Indexing by the first attack's victim alone left
     * the fight unreachable by name for everybody else in it - a brawl that opened with the killer
     * taking a hit, or with them taking fall damage, ended up filed under the killer. The death
     * lookup then found nothing, fell back to an empty fight, and the investigation was built with
     * no attacks and therefore no weapon to turn into evidence.
     */
    private static @NotNull Set<UUID> victimIds(@NotNull FightDto fight) {
        Set<UUID> victims = new HashSet<>();
        for (AttackDto attackDto : fight.getAttacks()) {
            UUID victimId = attackDto.getVictimUniqueIdentifier();
            victims.add(victimId);
        }
        return victims;
    }
}
