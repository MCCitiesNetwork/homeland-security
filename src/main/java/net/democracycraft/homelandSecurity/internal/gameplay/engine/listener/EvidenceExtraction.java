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

        for (AttackDto attackDto : fight.getAttacks()) {
            if (attackDto instanceof WeaponAttackDto weaponDamageDto && weaponDamageDto.getAttackerUniqueIdentifier().equals(victimId)) {
                byte[] weaponBytes = weaponDamageDto.getWeaponBytes();
                if (weaponBytes != null && weaponBytes.length > 0) out.add(weaponBytes);
            } else if (attackDto instanceof ProjectileAttackDto pd && pd.getAttackerUniqueIdentifier().equals(victimId)) {
                byte[] weaponBytes = pd.getWeaponBytes();
                if (weaponBytes != null && weaponBytes.length > 0) out.add(weaponBytes);
            }
        }

        return out;
    }

    static @NotNull Map<UUID, List<byte[]>> resolveWeaponsByAttacker(@NotNull FightDto fight, @NotNull UUID victimId) {
        Map<UUID, List<byte[]>> out = new HashMap<>();

        for (AttackDto attackDto : fight.getAttacks()) {
            if (!(attackDto instanceof AttackerAttackDto attackerDamageDto)) continue;
            UUID attackerId = attackerDamageDto.getAttackerUniqueIdentifier();
            if (attackerId.equals(victimId)) continue;

            if (!(attackDto instanceof WeaponAttackDto wd)) continue;

            byte[] weaponBytes = wd.getWeaponBytes();
            if (weaponBytes == null || weaponBytes.length == 0) continue;

            out.computeIfAbsent(attackerId, k -> new ArrayList<>()).add(weaponBytes);
        }

        return out;
    }

    static @NotNull Map<UUID, List<byte[]>> resolveProjectileBytesByShooter(@NotNull FightDto fight) {
        Map<UUID, List<byte[]>> out = new HashMap<>();

        for (AttackDto a : fight.getAttacks()) {
            if (a instanceof ProjectileAttackDto pd) {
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

