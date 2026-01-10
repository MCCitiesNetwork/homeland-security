package net.democracycraft.homelandSecurity.internal.gameplay.engine.listener;

import net.democracycraft.homelandSecurity.api.data.damage.*;
import org.jetbrains.annotations.NotNull;

import java.util.*;

/**
 * Responsible for extracting initial evidence inputs from a fight snapshot.
 */
final class EvidenceExtraction {

    private EvidenceExtraction() {}

    static @NotNull List<byte[]> resolveVictimWeaponBytesList(@NotNull FightDto fight, @NotNull UUID victimId) {
        List<byte[]> out = new ArrayList<>();

        for (DamageDto damageDto : fight.getAttacks()) {
            if (damageDto instanceof WeaponDamageDto weaponDamageDto && weaponDamageDto.getAttackerUniqueIdentifier().equals(victimId)) {
                byte[] weaponBytes = weaponDamageDto.getWeaponBytes();
                if (weaponBytes != null && weaponBytes.length > 0) out.add(weaponBytes);
            } else if (damageDto instanceof ProjectileDamageDto pd && pd.getAttackerUniqueIdentifier().equals(victimId)) {
                byte[] weaponBytes = pd.getWeaponBytes();
                if (weaponBytes != null && weaponBytes.length > 0) out.add(weaponBytes);
            }
        }

        return out;
    }

    static @NotNull Map<UUID, List<byte[]>> resolveWeaponsByAttacker(@NotNull FightDto fight, @NotNull UUID victimId) {
        Map<UUID, List<byte[]>> out = new HashMap<>();

        for (DamageDto damageDto : fight.getAttacks()) {
            if (!(damageDto instanceof AttackerDamageDto attackerDamageDto)) continue;
            UUID attackerId = attackerDamageDto.getAttackerUniqueIdentifier();
            if (attackerId.equals(victimId)) continue;

            if (!(damageDto instanceof WeaponDamageDto wd)) continue;

            byte[] weaponBytes = wd.getWeaponBytes();
            if (weaponBytes == null || weaponBytes.length == 0) continue;

            out.computeIfAbsent(attackerId, k -> new ArrayList<>()).add(weaponBytes);
        }

        return out;
    }

    static @NotNull Map<UUID, List<byte[]>> resolveProjectileBytesByShooter(@NotNull FightDto fight) {
        Map<UUID, List<byte[]>> out = new HashMap<>();

        for (DamageDto a : fight.getAttacks()) {
            if (a instanceof ProjectileDamageDto pd) {
                UUID shooterId = pd.getAttackerUniqueIdentifier();
                byte[] bytes = pd.getProjectileBytes();
                if (bytes != null && bytes.length > 0) {
                    out.computeIfAbsent(shooterId, k -> new ArrayList<>()).add(bytes);
                }
            }
        }

        return out;
    }
}

