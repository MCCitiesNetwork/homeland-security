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
import java.util.concurrent.TimeUnit;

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

        // If driven clues are not loaded yet, wait a short time for the async loader to finish
        if (availableClues.isEmpty()) {
            try {
                CompletableFuture<Void> loadedFuture = plugin.getDrivenItemClueManager().getLoadedFuture();
                if (loadedFuture != null && !loadedFuture.isDone()) {
                    plugin.getLogger().info("[ClueCollector] Driven clues not yet loaded; waiting up to 1000ms for load to complete");
                    try {
                        loadedFuture.get(1000, TimeUnit.MILLISECONDS);
                    } catch (Exception e) {
                        plugin.getLogger().warning("[ClueCollector] Timed out or failed while waiting for driven clues to load: " + e.getMessage());
                    }
                    // re-read available clues after wait
                    availableClues = plugin.getDrivenItemClueManager().getActiveClues();
                }
            } catch (Exception ignored) {}
        }

        plugin.getLogger().info("[ClueCollector] Adding item evidence clues. Max clues: " + amount
                + ", Evidence items: " + evidenceItems.size()
                + ", Available driven clues: " + availableClues.size());

        // Debug: list available clues' trigger types and materials to help reproduce race/mismatch
        try {
            plugin.getLogger().info("[ClueCollector] Available driven clues debug: " + availableClues.stream()
                    .map(c -> c.getTriggerAttackType() + "/" + c.getTriggerMaterials()).toList());
        } catch (Exception ignored) {}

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


            Material material = resolveMaterial(materialName);
            if (material == null) {
                plugin.getLogger().warning("[ClueCollector] Could not match material: " + materialName);
                continue;
            }

            plugin.getLogger().info("[ClueCollector] Processing evidence with material: " + material + ", attack type: " + evidence.attackType);

            // Attempt matching with fallbacks to be more robust against config mismatches
            List<DrivenItemClue> matchingClues;
            String matchingStage = "strict";

            // Strict: material matches (or generic) AND attack type matches
            matchingClues = new ArrayList<>(availableClues.stream().filter(clue -> (
                    (clue.getTriggerMaterials().contains(material) || clue.getTriggerMaterials().isEmpty())
            ) && clue.getTriggerAttackType() == evidence.attackType ).toList());

            // Fallback 1: material match regardless of attack type
            if (matchingClues.isEmpty()) {
                matchingStage = "material-only";
                matchingClues = new ArrayList<>(availableClues.stream().filter(clue -> (
                        clue.getTriggerMaterials().contains(material) || clue.getTriggerMaterials().isEmpty()
                )).toList());
            }

            // Fallback 2: attack type match regardless of material
            if (matchingClues.isEmpty()) {
                matchingStage = "attack-only";
                matchingClues = new ArrayList<>(availableClues.stream().filter(clue -> (
                        clue.getTriggerAttackType() == evidence.attackType
                )).toList());
            }

            // Fallback 3: generic clues only (triggerMaterials empty) any attack type
            if (matchingClues.isEmpty()) {
                matchingStage = "generic";
                matchingClues = new ArrayList<>(availableClues.stream().filter(clue -> clue.getTriggerMaterials().isEmpty()).toList());
            }

            if(matchingClues.isEmpty()) {
                // log additional context to debug why matching failed
                plugin.getLogger().warning("[ClueCollector] No matching driven clues found for material: " + material + " and attack type: " + evidence.attackType
                        + ", availableClues=" + availableClues.size() + ", attemptedStage=" + matchingStage);
                try {
                    plugin.getLogger().warning("[ClueCollector] availableClues detail: " + availableClues.stream()
                            .map(c -> c.getTriggerAttackType() + "/" + c.getTriggerMaterials()).toList());
                } catch (Exception ignored2) {}
                continue;
            }

            plugin.getLogger().info("[ClueCollector] Found " + matchingClues.size() + " matching driven clues (stage=" + matchingStage + ")");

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

    /**
     * Resolve a material name from evidence bytes robustly by trying several common formats.
     */
    private Material resolveMaterial(String materialName) {
        if (materialName == null) return null;
        Material m = Material.matchMaterial(materialName);
        if (m != null) return m;

        // strip namespace if present: minecraft:iron_sword -> iron_sword
        if (materialName.contains(":")) {
            String stripped = materialName.substring(materialName.indexOf(":") + 1);
            m = Material.matchMaterial(stripped);
            if (m != null) return m;
            // try uppercase with underscores
            m = Material.matchMaterial(stripped.toUpperCase(Locale.ROOT));
            if (m != null) return m;
        }

        // try replacing ':' with '_' and uppercase
        String replaced = materialName.replace(':', '_').toUpperCase(Locale.ROOT);
        m = Material.matchMaterial(replaced);
        if (m != null) return m;

        // final attempt: uppercase original
        return Material.matchMaterial(materialName.toUpperCase(Locale.ROOT));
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
