package com.minecraftcitiesnetwork.homelandsecurity.investigation.fight;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AttackerAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.FightDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.FightManager;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Default {@link FightManager} implementation.
 */
public class FightManagerImp implements FightManager {

    private final @NotNull Map<UUID, FightDto> byId = new ConcurrentHashMap<>();
    private final @NotNull Map<UUID, Set<FightDto>> byVictim = new ConcurrentHashMap<>();
    private final @NotNull Map<UUID, Set<FightDto>> byAttacker = new ConcurrentHashMap<>();

    @Override
    public @NotNull Collection<FightDto> fights() {
        return Collections.unmodifiableCollection(new ArrayList<>(byId.values()));
    }

    @Override
    public @NotNull Optional<FightDto> getFight(@NotNull UUID fightUniqueIdentifier) {
        Objects.requireNonNull(fightUniqueIdentifier, "fightUniqueIdentifier");
        return Optional.ofNullable(byId.get(fightUniqueIdentifier));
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
        UUID id = Objects.requireNonNull(fight.fightUniqueIdentifier(), "fight.getFightUniqueIdentifier()");

        FightDto previous = byId.put(id, fight);
        if (previous != null) {
            removeFromIndexes(previous);
        }

        for (UUID victimId : victimIds(fight)) {
            byVictim.computeIfAbsent(victimId, _ -> ConcurrentHashMap.newKeySet()).add(fight);
        }

        for (AttackerAttackDto ad : fight.damageManager().getDamagesByType(AttackerAttackDto.class)) {
            UUID attackerId = ad.attackerUniqueIdentifier();
            byAttacker.computeIfAbsent(attackerId, _ -> ConcurrentHashMap.newKeySet()).add(fight);
        }
    }

    @Override
    public void removeFight(@NotNull FightDto fight) {
        Objects.requireNonNull(fight, "fight");
        UUID id = fight.fightUniqueIdentifier();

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

        for (AttackerAttackDto ad : fight.damageManager().getDamagesByType(AttackerAttackDto.class)) {
            UUID attackerId = ad.attackerUniqueIdentifier();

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
        for (AttackDto attackDto : fight.attacks()) {
            UUID victimId = attackDto.victimUniqueIdentifier();
            victims.add(victimId);
        }
        return victims;
    }
}
