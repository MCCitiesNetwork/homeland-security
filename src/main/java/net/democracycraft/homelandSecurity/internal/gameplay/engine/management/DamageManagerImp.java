package net.democracycraft.homelandSecurity.internal.gameplay.engine.management;

import net.democracycraft.homelandSecurity.api.data.damage.AttackerAttackDto;
import net.democracycraft.homelandSecurity.api.data.damage.AttackDto;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.DamageManager;
import org.jetbrains.annotations.NotNull;
import org.jspecify.annotations.NonNull;

import java.util.*;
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

    private final Map<Class<? extends AttackDto>, List<AttackDto>> damagesByType = new ConcurrentHashMap<>();
    private final Map<UUID, List<AttackDto>> damagesByVictim = new ConcurrentHashMap<>();
    private final Map<UUID, List<AttackerAttackDto>> damagesByAttacker = new ConcurrentHashMap<>();

    public DamageManagerImp() {}

    @Override
    public @NonNull Collection<AttackDto> getDamages() {
        return damagesByType.values().stream()
                .flatMap(List::stream)
                .collect(Collectors.toSet());
    }

    @Override
    @SuppressWarnings("unchecked")
    public <DamageType extends AttackDto> @NonNull Collection<DamageType> getDamagesByType(@NonNull Class<DamageType> typeClass) {
        return (Collection<DamageType>) damagesByType.computeIfAbsent(
                typeClass,
                ignored -> Collections.synchronizedList(new ArrayList<>())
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
    public <DamageType extends AttackDto> void addDamage(DamageType damage) {
        if (damage == null) return;

        // Victim index
        UUID victimId = damage.getVictimUniqueIdentifier();
        damagesByVictim
                .computeIfAbsent(victimId, k -> Collections.synchronizedList(new ArrayList<>()))
                .add(damage);

        // Attacker index
        if (damage instanceof AttackerAttackDto ad) {
            UUID attackerId = ad.getAttackerUniqueIdentifier();
            damagesByAttacker
                    .computeIfAbsent(attackerId, k -> Collections.synchronizedList(new ArrayList<>()))
                    .add(ad);
        }

        // Type index
        Set<Class<? extends AttackDto>> types = findAllTypes(damage.getClass());
        for (Class<? extends AttackDto> type : types) {
            addDamageToInternalMap(type, damage);
        }
    }

    @Override
    public void removeDamage(@NonNull AttackDto damage) {
        if (damage == null) return;

        // Victim index
        UUID victimId = damage.getVictimUniqueIdentifier();
        {
            List<AttackDto> list = damagesByVictim.get(victimId);
            if (list != null) {
                list.remove(damage);
                if (list.isEmpty()) damagesByVictim.remove(victimId);
            }
        }

        // Attacker index
        if (damage instanceof AttackerAttackDto ad) {
            UUID attackerId = ad.getAttackerUniqueIdentifier();
            List<AttackerAttackDto> list = damagesByAttacker.get(attackerId);
            if (list != null) {
                list.remove(ad);
                if (list.isEmpty()) damagesByAttacker.remove(attackerId);
            }
        }

        // Type index
        Set<Class<? extends AttackDto>> types = findAllTypes(damage.getClass());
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
    private <DamageType extends AttackDto> void addDamageToInternalMap(Class<? extends AttackDto> type, AttackDto damage) {
        Class<DamageType> targetClass = (Class<DamageType>) type;
        DamageType target = (DamageType) damage;
        getDamagesByType(targetClass).add(target);
    }

    @SuppressWarnings("unchecked")
    private @NotNull Set<Class<? extends AttackDto>> findAllTypes(Class<?> clazz) {
        Set<Class<? extends AttackDto>> types = new HashSet<>();

        while (clazz != null && AttackDto.class.isAssignableFrom(clazz)) {
            types.add((Class<? extends AttackDto>) clazz);

            for (Class<?> anInterface : clazz.getInterfaces()) {
                if (AttackDto.class.isAssignableFrom(anInterface)) {
                    types.add((Class<? extends AttackDto>) anInterface);
                    types.addAll(findAllTypes(anInterface));
                }
            }

            clazz = clazz.getSuperclass();
        }

        return types;
    }
}
