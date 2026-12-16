package com.minecraftcitiesnetwork.homelandsecurity.investigation.fight;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AttackerAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.DamageManager;
import com.minecraftcitiesnetwork.homelandsecurity.util.ClassHierarchy;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * Default {@link DamageManager} implementation.
 * <p>
 * This manager stores damage records by type in a map keyed by {@code Class<? extends DamageDto>}.
 * When a damage record is added, it is registered not only under its concrete class but also under:
 * <ul>
 *     <li>all superclasses up the hierarchy (until {@link AttackDto}), and</li>
 *     <li>all implemented interfaces that extend {@link AttackDto} (recursively).</li>
 * </ul>
 */
public class DamageManagerImp implements DamageManager {

    private final @NotNull Map<Class<? extends AttackDto>, List<AttackDto>> damagesByType = new ConcurrentHashMap<>();
    private final @NotNull Map<UUID, List<AttackDto>> damagesByVictim = new ConcurrentHashMap<>();
    private final @NotNull Map<UUID, List<AttackerAttackDto>> damagesByAttacker = new ConcurrentHashMap<>();

    public DamageManagerImp() {}

    @Override
    public @NotNull Collection<AttackDto> damages() {
        return damagesByType.values().stream()
                .flatMap(List::stream)
                .collect(Collectors.toSet());
    }

    @Override
    @SuppressWarnings("unchecked")
    public <DamageType extends AttackDto> @NotNull Collection<DamageType> getDamagesByType(@NotNull Class<DamageType> typeClass) {
        return (Collection<DamageType>) damagesByType.computeIfAbsent(
                typeClass,
                _ -> Collections.synchronizedList(new ArrayList<>())
        );
    }

    @Override
    public @NotNull Collection<AttackDto> getDamagesByVictim(@NotNull UUID victimUniqueIdentifier) {
        Objects.requireNonNull(victimUniqueIdentifier, "victimUniqueIdentifier");
        List<AttackDto> list = damagesByVictim.get(victimUniqueIdentifier);
        if (list == null || list.isEmpty()) return Collections.emptyList();
        return List.copyOf(list); // defensive copy
    }

    @Override
    public @NotNull Collection<AttackerAttackDto> getDamagesByAttacker(@NotNull UUID attackerUniqueIdentifier) {
        Objects.requireNonNull(attackerUniqueIdentifier, "attackerUniqueIdentifier");
        List<AttackerAttackDto> list = damagesByAttacker.get(attackerUniqueIdentifier);
        if (list == null || list.isEmpty()) return Collections.emptyList();
        return List.copyOf(list); // defensive copy
    }

    @Override
    public @NotNull <DamageType extends AttackDto> Collection<DamageType> getDamagesByAttackerAndType(@NotNull UUID attackerUniqueIdentifier,
                                                                                                      @NotNull Class<DamageType> typeClass) {
        Objects.requireNonNull(attackerUniqueIdentifier, "attackerUniqueIdentifier");
        Objects.requireNonNull(typeClass, "typeClass");

        List<AttackerAttackDto> attackerList = damagesByAttacker.get(attackerUniqueIdentifier);
        if (attackerList == null || attackerList.isEmpty()) return Collections.emptyList();

        return attackerList.stream()
                .filter(typeClass::isInstance)
                .map(typeClass::cast)
                .toList();
    }

    @Override
    public <DamageType extends AttackDto> void addDamage(@NotNull DamageType damage) {
        Objects.requireNonNull(damage, "damage");

        // Victim index
        UUID victimId = damage.victimUniqueIdentifier();
        damagesByVictim
                .computeIfAbsent(victimId, _ -> Collections.synchronizedList(new ArrayList<>()))
                .add(damage);

        // Attacker index
        if (damage instanceof AttackerAttackDto ad) {
            UUID attackerId = ad.attackerUniqueIdentifier();
            damagesByAttacker
                    .computeIfAbsent(attackerId, _ -> Collections.synchronizedList(new ArrayList<>()))
                    .add(ad);
        }

        // Type index
        Set<Class<? extends AttackDto>> types = ClassHierarchy.<AttackDto>within(AttackDto.class, damage.getClass());
        for (Class<? extends AttackDto> type : types) {
            addDamageToInternalMap(type, damage);
        }
    }

    @Override
    public void removeDamage(@NotNull AttackDto damage) {
        Objects.requireNonNull(damage, "damage");

        // Victim index
        UUID victimId = damage.victimUniqueIdentifier();
        {
            List<AttackDto> list = damagesByVictim.get(victimId);
            if (list != null) {
                list.remove(damage);
                if (list.isEmpty()) damagesByVictim.remove(victimId);
            }
        }

        // Attacker index
        if (damage instanceof AttackerAttackDto ad) {
            UUID attackerId = ad.attackerUniqueIdentifier();
            List<AttackerAttackDto> list = damagesByAttacker.get(attackerId);
            if (list != null) {
                list.remove(ad);
                if (list.isEmpty()) damagesByAttacker.remove(attackerId);
            }
        }

        // Type index
        Set<Class<? extends AttackDto>> types = ClassHierarchy.<AttackDto>within(AttackDto.class, damage.getClass());
        for (Class<? extends AttackDto> type : types) {
            List<AttackDto> list = damagesByType.get(type);
            if (list != null) {
                list.remove(damage);
                if (list.isEmpty()) {
                    damagesByType.remove(type);
                }
            }
        }
    }

    @SuppressWarnings("unchecked")
    private <DamageType extends AttackDto> void addDamageToInternalMap(@NotNull Class<? extends AttackDto> type, @NotNull AttackDto damage) {
        Class<DamageType> targetClass = (Class<DamageType>) type;
        DamageType target = (DamageType) damage;
        getDamagesByType(targetClass).add(target);
    }
}
