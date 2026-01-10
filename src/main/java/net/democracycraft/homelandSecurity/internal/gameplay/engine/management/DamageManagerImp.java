package net.democracycraft.homelandSecurity.internal.gameplay.engine.management;

import net.democracycraft.homelandSecurity.api.data.damage.AttackerDamageDto;
import net.democracycraft.homelandSecurity.api.data.damage.DamageDto;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.DamageManager;
import org.jetbrains.annotations.NotNull;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * Default {@link DamageManager} implementation.
 * <p>
 * This manager stores damage records by type in a map keyed by {@code Class<? extends DamageDto>}.
 * When a damage record is added, it is registered not only under its concrete class but also under:
 * <ul>
 *     <li>all superclasses up the hierarchy (until {@link DamageDto}), and</li>
 *     <li>all implemented interfaces that extend {@link DamageDto} (recursively).</li>
 * </ul>
 */
public class DamageManagerImp implements DamageManager {

    private final Map<Class<? extends DamageDto>, List<DamageDto>> damagesByType = new ConcurrentHashMap<>();
    private final Map<UUID, List<DamageDto>> damagesByVictim = new ConcurrentHashMap<>();
    private final Map<UUID, List<AttackerDamageDto>> damagesByAttacker = new ConcurrentHashMap<>();

    public DamageManagerImp() {}

    @Override
    public Collection<DamageDto> getDamages() {
        return damagesByType.values().stream()
                .flatMap(List::stream)
                .collect(Collectors.toSet());
    }

    @Override
    @SuppressWarnings("unchecked")
    public <DamageType extends DamageDto> Collection<DamageType> getDamagesByType(Class<DamageType> typeClass) {
        return (Collection<DamageType>) damagesByType.computeIfAbsent(
                typeClass,
                ignored -> Collections.synchronizedList(new ArrayList<>())
        );
    }

    @Override
    public @NotNull Collection<DamageDto> getDamagesByVictim(@NotNull UUID victimUniqueIdentifier) {
        Objects.requireNonNull(victimUniqueIdentifier, "victimUniqueIdentifier");
        List<DamageDto> list = damagesByVictim.get(victimUniqueIdentifier);
        if (list == null || list.isEmpty()) return Collections.emptyList();
        return List.copyOf(list); // defensive copy
    }

    @Override
    public @NotNull Collection<AttackerDamageDto> getDamagesByAttacker(@NotNull UUID attackerUniqueIdentifier) {
        Objects.requireNonNull(attackerUniqueIdentifier, "attackerUniqueIdentifier");
        List<AttackerDamageDto> list = damagesByAttacker.get(attackerUniqueIdentifier);
        if (list == null || list.isEmpty()) return Collections.emptyList();
        return List.copyOf(list); // defensive copy
    }

    @Override
    public @NotNull <DamageType extends DamageDto> Collection<DamageType> getDamagesByAttackerAndType(@NotNull UUID attackerUniqueIdentifier,
                                                                                                     @NotNull Class<DamageType> typeClass) {
        Objects.requireNonNull(attackerUniqueIdentifier, "attackerUniqueIdentifier");
        Objects.requireNonNull(typeClass, "typeClass");

        List<AttackerDamageDto> attackerList = damagesByAttacker.get(attackerUniqueIdentifier);
        if (attackerList == null || attackerList.isEmpty()) return Collections.emptyList();

        return attackerList.stream()
                .filter(typeClass::isInstance)
                .map(typeClass::cast)
                .toList();
    }

    @Override
    public <DamageType extends DamageDto> void addDamage(DamageType damage) {
        if (damage == null) return;

        // Victim index
        UUID victimId = damage.getVictimUniqueIdentifier();
        damagesByVictim
                .computeIfAbsent(victimId, k -> Collections.synchronizedList(new ArrayList<>()))
                .add(damage);

        // Attacker index
        if (damage instanceof AttackerDamageDto ad) {
            UUID attackerId = ad.getAttackerUniqueIdentifier();
            damagesByAttacker
                    .computeIfAbsent(attackerId, k -> Collections.synchronizedList(new ArrayList<>()))
                    .add(ad);
        }

        // Type index
        Set<Class<? extends DamageDto>> types = findAllTypes(damage.getClass());
        for (Class<? extends DamageDto> type : types) {
            addDamageToInternalMap(type, damage);
        }
    }

    @Override
    public void removeDamage(DamageDto damage) {
        if (damage == null) return;

        // Victim index
        UUID victimId = damage.getVictimUniqueIdentifier();
        {
            List<DamageDto> list = damagesByVictim.get(victimId);
            if (list != null) {
                list.remove(damage);
                if (list.isEmpty()) damagesByVictim.remove(victimId);
            }
        }

        // Attacker index
        if (damage instanceof AttackerDamageDto ad) {
            UUID attackerId = ad.getAttackerUniqueIdentifier();
            List<AttackerDamageDto> list = damagesByAttacker.get(attackerId);
            if (list != null) {
                list.remove(ad);
                if (list.isEmpty()) damagesByAttacker.remove(attackerId);
            }
        }

        // Type index
        Set<Class<? extends DamageDto>> types = findAllTypes(damage.getClass());
        for (Class<? extends DamageDto> type : types) {
            List<DamageDto> list = damagesByType.get(type);
            if (list != null) {
                list.remove(damage);
                if (list.isEmpty()) {
                    damagesByType.remove(type);
                }
            }
        }
    }

    @SuppressWarnings("unchecked")
    private <DamageType extends DamageDto> void addDamageToInternalMap(Class<? extends DamageDto> type, DamageDto damage) {
        Class<DamageType> targetClass = (Class<DamageType>) type;
        DamageType target = (DamageType) damage;
        getDamagesByType(targetClass).add(target);
    }

    @SuppressWarnings("unchecked")
    private @NotNull Set<Class<? extends DamageDto>> findAllTypes(Class<?> clazz) {
        Set<Class<? extends DamageDto>> types = new HashSet<>();

        while (clazz != null && DamageDto.class.isAssignableFrom(clazz)) {
            types.add((Class<? extends DamageDto>) clazz);

            for (Class<?> anInterface : clazz.getInterfaces()) {
                if (DamageDto.class.isAssignableFrom(anInterface)) {
                    types.add((Class<? extends DamageDto>) anInterface);
                    types.addAll(findAllTypes(anInterface));
                }
            }

            clazz = clazz.getSuperclass();
        }

        return types;
    }
}
