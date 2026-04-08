package net.democracycraft.homelandSecurity.internal.gameplay.engine.management;

import io.papermc.paper.entity.CollarColorable;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.data.TimestampDto;
import net.democracycraft.homelandSecurity.api.data.damage.*;
import net.democracycraft.homelandSecurity.api.gameplay.corpse.EntityCorpse;
import net.democracycraft.homelandSecurity.api.gameplay.corpse.PlayerCorpse;
import net.democracycraft.homelandSecurity.api.gameplay.corpse.TameableCorpse;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.Clue;
import net.democracycraft.homelandSecurity.api.driven.DrivenItemClue;
import net.democracycraft.homelandSecurity.internal.data.config.management.ClueCollectorConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.clues.corpse.entity.PlayerCorpseImp;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.clues.corpse.entity.TameableCorpseImp;
import net.kyori.adventure.nbt.BinaryTagIO;
import net.kyori.adventure.nbt.BinaryTagIO.Compression;
import net.kyori.adventure.nbt.CompoundBinaryTag;
import org.bukkit.DyeColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.entity.Tameable;
import org.jetbrains.annotations.NotNull;
import org.jspecify.annotations.NonNull;

import java.io.ByteArrayInputStream;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ThreadLocalRandom;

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

    private final HomelandSecurity plugin;
    private final ClueCollectorConfig clueCollectorConfig;

    public ClueCollector(HomelandSecurity plugin, ClueCollectorConfig clueCollectorConfig) {
        this.plugin = plugin;
        this.clueCollectorConfig = clueCollectorConfig;
    }

    private record EvidenceItem(UUID owner, byte[] itemBytes, AttackType attackType) {}

    /**
     * Builds the initial clues for a player-victim investigation.
     */
    public @NotNull CompletableFuture<MurderInvestigation> createInvestigation(@NotNull Player victim,
                                                          @NotNull Location atCrimeLocation,
                                                          @NotNull TimestampDto timeOfDeath,
                                                          @NotNull FightDto fight) { // Removed 'plugin' arg as we have it in field
        UUID investigationUniqueIdentifier = UUID.randomUUID();
        List<Clue<?>> clues = new ArrayList<>();

        EntityCorpse<?> corpse = createCorpse(investigationUniqueIdentifier, victim, atCrimeLocation, timeOfDeath);
        clues.add(corpse);

        addItemEvidenceClues(
                clues,
                investigationUniqueIdentifier,
                atCrimeLocation,
                collectEvidenceFromFight(fight),
                plugin
        );

        return plugin.getMurderInvestigationFactory().create(investigationUniqueIdentifier, victim, atCrimeLocation, fight, clues, corpse);
    }

    public ClueCollectorConfig getClueCollectorConfig() {
        return clueCollectorConfig;
    }

    /**
     * Builds the initial clues for a tameable-victim investigation.
     * <p>
     * Note: only supported when the tameable has an owner UUID.
     */
    public @NotNull CompletableFuture<MurderInvestigation> createInvestigation(@NotNull Tameable victim,
                                                          @NotNull Location atCrimeLocation,
                                                          @NotNull TimestampDto timeOfDeath,
                                                          @NotNull FightDto fight) { // Removed 'plugin' arg

        UUID investigationUniqueIdentifier = UUID.randomUUID();
        List<Clue<?>> clues = new ArrayList<>();

        EntityCorpse<?> corpse = createCorpse(investigationUniqueIdentifier, victim, atCrimeLocation, timeOfDeath);
        clues.add(corpse);

        addItemEvidenceClues(
                clues,
                investigationUniqueIdentifier,
                atCrimeLocation,
                collectEvidenceFromFight(fight),
                plugin
        );

        return plugin.getMurderInvestigationFactory().create(investigationUniqueIdentifier, victim, atCrimeLocation, fight, clues, corpse);
    }


    private boolean hasBytes(byte[] bytes) {
        return bytes != null && bytes.length > 0;
    }

    private @NonNull List<EvidenceItem> collectEvidenceFromFight(@NonNull FightDto fight) {
        List<EvidenceItem> evidence = new ArrayList<>();
        for (AttackDto attack : fight.getAttacks()) {
            if (attack instanceof ProjectileAttackDto pad) {
                if (hasBytes(pad.getWeaponBytes())) {
                    evidence.add(new EvidenceItem(pad.getAttackerUniqueIdentifier(), pad.getWeaponBytes(), AttackType.PROJECTILE));
                }
                if (hasBytes(pad.getProjectileBytes())) {
                    evidence.add(new EvidenceItem(pad.getAttackerUniqueIdentifier(), pad.getProjectileBytes(), AttackType.PROJECTILE));
                }
            } else if (attack instanceof WeaponAttackDto wad) {
                if (hasBytes(wad.getWeaponBytes())) {
                    evidence.add(new EvidenceItem(wad.getAttackerUniqueIdentifier(), wad.getWeaponBytes(), AttackType.MELEE));
                }
            }
        }
        return evidence;
    }

    private void addItemEvidenceClues(@NotNull List<Clue<?>> clues,
                                             @NotNull UUID investigationUniqueIdentifier,
                                             @NotNull Location clueLocation,
                                             @NotNull List<EvidenceItem> evidenceItems,
                                             @NotNull HomelandSecurity plugin) {
        int amount = clueCollectorConfig.getMaxItemClues();

        Collection<DrivenItemClue> availableClues = plugin.getDrivenItemClueManager().getActiveClues();

        plugin.getLogger().info("[ClueCollector] Adding item evidence clues. Max clues: " + amount
                + ", Evidence items: " + evidenceItems.size()
                + ", Available driven clues: " + availableClues.size());

        for (EvidenceItem evidence : evidenceItems) {
            if (clues.size() >= amount + 1) break; // +1 for corpse

            String materialName = null;
            try {
                CompoundBinaryTag tag = BinaryTagIO.reader().read(new ByteArrayInputStream(evidence.itemBytes), Compression.GZIP);
                materialName = tag.getString("id");
            } catch (Exception ignored) {
                try {
                    CompoundBinaryTag tag = BinaryTagIO.reader().read(new ByteArrayInputStream(evidence.itemBytes));
                    materialName = tag.getString("id");
                } catch (Exception ignored2) {}
            }

            if (materialName == null || materialName.isEmpty()) {
                plugin.getLogger().warning("[ClueCollector] Could not parse material name from evidence bytes");
                continue;
            }


            Material material = Material.matchMaterial(materialName);
            if (material == null) {
                plugin.getLogger().warning("[ClueCollector] Could not match material: " + materialName);
                continue;
            }

            plugin.getLogger().info("[ClueCollector] Processing evidence with material: " + material + ", attack type: " + evidence.attackType);

            // if no trigger materials, it's a generic clue that can apply to any material, still filter by attack type
            List<DrivenItemClue> matchingClues = new ArrayList<>(availableClues.stream().filter(clue -> (
                    clue.getTriggerMaterials().contains(material) || clue.getTriggerMaterials().isEmpty()
            ) && clue.getTriggerAttackType() == evidence.attackType ).toList());

            if(matchingClues.isEmpty()) {
                plugin.getLogger().warning("[ClueCollector] No matching driven clues found for material: " + material + " and attack type: " + evidence.attackType);
                continue;
            }

            plugin.getLogger().info("[ClueCollector] Found " + matchingClues.size() + " matching driven clues");

            DrivenItemClue selectedClue = matchingClues.get(ThreadLocalRandom.current().nextInt(matchingClues.size()));

            clues.add(
                    selectedClue.buildItemClue(
                            evidence.owner,
                            clueLocation,
                            investigationUniqueIdentifier
                    )
            );

            plugin.getLogger().info("[ClueCollector] Added ItemClue. Total clues now: " + clues.size());
        }

        plugin.getLogger().info("[ClueCollector] Finished adding evidence clues. Final clue count: " + clues.size() + " (including corpse)");
    }

    private @NotNull PlayerCorpse createCorpse(@NotNull UUID investigationUniqueIdentifier,
                                              @NotNull Player victim,
                                              @NotNull Location location,
                                              @NotNull TimestampDto timeOfDeath) {
        UUID corpseId = UUID.randomUUID();
        return new PlayerCorpseImp(victim, investigationUniqueIdentifier, corpseId, location, timeOfDeath, plugin);
    }

    private @NotNull TameableCorpse createCorpse(@NotNull UUID investigationUniqueIdentifier,
                                                @NotNull Tameable victim,
                                                @NotNull Location location,
                                                @NotNull TimestampDto timeOfDeath) {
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
