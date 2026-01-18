package net.democracycraft.homelandSecurity.internal.gameplay.engine.management;

import io.papermc.paper.entity.CollarColorable;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.data.TimestampDto;
import net.democracycraft.homelandSecurity.api.data.damage.FightDto;
import net.democracycraft.homelandSecurity.api.gameplay.corpse.EntityCorpse;
import net.democracycraft.homelandSecurity.api.gameplay.corpse.PlayerCorpse;
import net.democracycraft.homelandSecurity.api.gameplay.corpse.TameableCorpse;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.Clue;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.ItemClue;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.MurderInvestigationFactory;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.clues.corpse.entity.PlayerCorpseImp;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.clues.corpse.entity.TameableCorpseImp;
import net.kyori.adventure.text.Component;
import org.bukkit.DyeColor;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.entity.Tameable;
import org.bukkit.entity.Wolf;
import org.jetbrains.annotations.NotNull;

import java.nio.ByteBuffer;
import java.util.*;

/**
 * Helper responsible for collecting investigation clues from runtime data.
 * <p>
 * Responsibilities:
 * <ul>
 *     <li>Create a corpse clue for the victim.</li>
 *     <li>Select and wrap item evidence bytes into {@link Clue} instances with descriptions.</li>
 * </ul>
 */
public final class ClueCollector {

    private ClueCollector() {}

    /** Max number of evidence item clues to include (temporary constant; make configurable later). */
    public static final int MAX_ITEM_EVIDENCE_CLUES = 6;

    // Centralized text constants (easy to move to config later)
    public static final String INVESTIGATION_TITLE_DEFAULT = "Murder Investigation";

    /**
     * Builds the initial clues for a player-victim investigation.
     */
    public static @NotNull MurderInvestigation createInvestigation(@NotNull Player victim,
                                                                   @NotNull Location atCrimeLocation,
                                                                   @NotNull TimestampDto timeOfDeath,
                                                                   @NotNull FightDto fight,
                                                                   @NotNull List<byte[]> victimWeaponBytesList,
                                                                   @NotNull Map<UUID, List<byte[]>> weaponsByAttacker,
                                                                   @NotNull Map<UUID, List<byte[]>> projectileBytesByShooter,
                                                                   @NotNull HomelandSecurity plugin) {
        UUID investigationUniqueIdentifier = UUID.randomUUID();
        List<Clue<?>> clues = new ArrayList<>();

        EntityCorpse<?> corpse = createCorpse(investigationUniqueIdentifier, victim, atCrimeLocation, timeOfDeath,plugin);
        clues.add(corpse);

        addItemEvidenceClues(
                clues,
                investigationUniqueIdentifier,
                victim.getUniqueId(),
                atCrimeLocation,
                victimWeaponBytesList,
                weaponsByAttacker,
                projectileBytesByShooter
        );

        return MurderInvestigationFactory.create(investigationUniqueIdentifier, victim, atCrimeLocation, fight, clues, corpse);
    }

    /**
     * Builds the initial clues for a tameable-victim investigation.
     * <p>
     * Note: only supported when the tameable has an owner UUID.
     */
    public static @NotNull MurderInvestigation createInvestigation(@NotNull Tameable victim,
                                                                   @NotNull Location atCrimeLocation,
                                                                   @NotNull TimestampDto timeOfDeath,
                                                                   @NotNull FightDto fight,
                                                                   @NotNull List<byte[]> victimWeaponBytesList,
                                                                   @NotNull Map<UUID, List<byte[]>> weaponsByAttacker,
                                                                   @NotNull Map<UUID, List<byte[]>> projectileBytesByShooter,
                                                                   @NotNull HomelandSecurity plugin) {

        UUID investigationUniqueIdentifier = UUID.randomUUID();
        List<Clue<?>> clues = new ArrayList<>();

        EntityCorpse<?> corpse = createCorpse(investigationUniqueIdentifier, victim, atCrimeLocation, timeOfDeath, plugin);
        clues.add(corpse);

        addItemEvidenceClues(
                clues,
                investigationUniqueIdentifier,
                victim.getUniqueId(),
                atCrimeLocation,
                victimWeaponBytesList,
                weaponsByAttacker,
                projectileBytesByShooter
        );

        return MurderInvestigationFactory.create(investigationUniqueIdentifier, victim, atCrimeLocation, fight, clues, corpse);
    }

    public static @NotNull Component defaultInvestigationTitle() {
        return Component.text(INVESTIGATION_TITLE_DEFAULT);
    }

    private static boolean hasBytes(byte[] bytes) {
        return bytes != null && bytes.length > 0;
    }

    private static void addItemEvidenceClues(@NotNull List<Clue<?>> clues,
                                             @NotNull UUID investigationUniqueIdentifier,
                                             @NotNull UUID victimUniqueIdentifier,
                                             @NotNull Location clueLocation,
                                             @NotNull List<byte[]> victimWeaponBytesList,
                                             @NotNull Map<UUID, List<byte[]>> weaponsByAttacker,
                                             @NotNull Map<UUID, List<byte[]>> projectileBytesByShooter) {
        int remaining = MAX_ITEM_EVIDENCE_CLUES;
        Set<ByteBuffer> seen = new HashSet<>();

        // Victim weapons, may include AIR as empty -> skipped
        for (byte[] vb : victimWeaponBytesList) {
            if (!hasBytes(vb)) continue;
            if (!seen.add(ByteBuffer.wrap(vb))) continue;

            clues.add(ItemClue.weaponOfVictim(victimUniqueIdentifier, clueLocation, vb, investigationUniqueIdentifier));
            if (--remaining <= 0) return;
        }

        // Attacker weapons, grouped by attacker
        for (Map.Entry<UUID, List<byte[]>> e : weaponsByAttacker.entrySet()) {
            UUID attackerId = e.getKey();
            List<byte[]> list = e.getValue();
            if (list == null) continue;
            for (byte[] ab : list) {
                if (!hasBytes(ab)) continue;
                if (!seen.add(ByteBuffer.wrap(ab))) continue;

                clues.add(ItemClue.weaponOfAttacker(attackerId, clueLocation, ab, investigationUniqueIdentifier));
                if (--remaining <= 0) return;
            }
        }

        // Projectiles (should never be empty)
        // Owner UUID is the shooter UUID.
        for (Map.Entry<UUID, List<byte[]>> e : projectileBytesByShooter.entrySet()) {
            UUID shooterId = e.getKey();
            List<byte[]> list = e.getValue();
            if (list == null) continue;
            for (byte[] proj : list) {
                if (!hasBytes(proj)) continue;
                if (!seen.add(ByteBuffer.wrap(proj))) continue;

                clues.add(ItemClue.projectile(shooterId, clueLocation, proj, investigationUniqueIdentifier));
                if (--remaining <= 0) return;
            }
        }
    }

    private static @NotNull PlayerCorpse createCorpse(@NotNull UUID investigationUniqueIdentifier,
                                                      @NotNull Player victim,
                                                      @NotNull Location location,
                                                      @NotNull TimestampDto timeOfDeath,
                                                      @NotNull HomelandSecurity plugin) {
        UUID corpseId = UUID.randomUUID();
        return new PlayerCorpseImp(victim, investigationUniqueIdentifier, corpseId, location, timeOfDeath, plugin);
    }

    private static @NotNull TameableCorpse createCorpse(@NotNull UUID investigationUniqueIdentifier,
                                                        @NotNull Tameable victim,
                                                        @NotNull Location location,
                                                        @NotNull TimestampDto timeOfDeath,
                                                        @NotNull HomelandSecurity plugin) {
        if (victim.getOwnerUniqueId() == null) {
            throw new IllegalArgumentException("Unsupported tameable corpse: missing owner UUID (" + victim.getType() + ")");
        }

        UUID corpseId = UUID.randomUUID();

        DyeColor collar = null;
        if (victim instanceof CollarColorable collarColorable) {
            collar = collarColorable.getCollarColor();
        }

        return new TameableCorpseImp(
                victim.getType(),
                investigationUniqueIdentifier,
                victim.getOwnerUniqueId(),
                victim.getUniqueId(),
                corpseId,
                timeOfDeath,
                location,
                victim.name(),
                collar,
                plugin
        );
    }
}
