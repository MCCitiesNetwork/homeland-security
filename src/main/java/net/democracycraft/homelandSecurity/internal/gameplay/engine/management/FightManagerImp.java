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

        UUID victimId = inferredVictimId(fight);

        if (victimId != null) {
            byVictim.computeIfAbsent(victimId, k -> ConcurrentHashMap.newKeySet()).add(fight);
        }

        for (AttackerAttackDto ad : fight.getDamageManager().getDamagesByType(AttackerAttackDto.class)) {
            UUID attackerId = ad.getAttackerUniqueIdentifier();
            byAttacker.computeIfAbsent(attackerId, k -> ConcurrentHashMap.newKeySet()).add(fight);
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
        UUID victimId = inferredVictimId(fight);
        if (victimId != null) {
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

    private static @Nullable UUID inferredVictimId(@NotNull FightDto fight) {
        for (AttackDto attackDto : fight.getAttacks()) {
            return attackDto.getVictimUniqueIdentifier();
        }
        return null;
    }
}
