package net.democracycraft.homelandSecurity.internal.gameplay.engine.management;

import net.democracycraft.homelandSecurity.internal.gameplay.investigation.CaseAttribution;
import net.democracycraft.homelandSecurity.internal.util.weapon.Firearms;
import io.papermc.paper.entity.CollarColorable;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.data.TimestampDto;
import net.democracycraft.homelandSecurity.api.data.damage.*;
import net.democracycraft.homelandSecurity.api.gameplay.corpse.EntityCorpse;
import net.democracycraft.homelandSecurity.api.gameplay.corpse.PlayerCorpse;
import net.democracycraft.homelandSecurity.api.gameplay.corpse.TameableCorpse;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.Clue;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.ItemClue;
import net.democracycraft.homelandSecurity.api.driven.DrivenItemClue;
import net.democracycraft.homelandSecurity.internal.data.config.management.ClueCollectorConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.clues.corpse.entity.PlayerCorpseImp;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.clues.corpse.entity.TameableCorpseImp;
import net.democracycraft.homelandSecurity.internal.util.StyledLog;
import net.kyori.adventure.nbt.BinaryTagIO;
import net.kyori.adventure.nbt.BinaryTagIO.Compression;
import net.kyori.adventure.nbt.CompoundBinaryTag;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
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

    public record EvidenceItem(UUID owner, byte[] itemBytes, AttackType attackType) {}

    /**
     * Builds the initial clues for a player-victim investigation.
     */
    public @NotNull CompletableFuture<MurderInvestigation> createInvestigation(
            @NotNull Player victim,
            @NotNull Location atCrimeLocation,
            @NotNull TimestampDto timeOfDeath,
            @NotNull FightDto fight
    ) {
        UUID investigationUniqueIdentifier = UUID.randomUUID();
        List<Clue<?>> clues = new ArrayList<>();

        EntityCorpse<?> corpse = createCorpse(investigationUniqueIdentifier, victim, atCrimeLocation, timeOfDeath);
        clues.add(corpse);

        List<EvidenceItem> evidenceItems = collectEvidenceFromFight(fight, victim.getUniqueId());

        return addItemEvidenceClues(
                clues,
                investigationUniqueIdentifier,
                atCrimeLocation,
                evidenceItems
        ).thenCompose(_ -> {
            if (!hasItemClues(clues)) {
                logEvidencelessFight(victim.getUniqueId(), fight, evidenceItems);
                return CompletableFuture.completedFuture(null);
            }
            return plugin.getMurderInvestigationFactory().create(investigationUniqueIdentifier, victim, atCrimeLocation, fight, clues, corpse);
        });
    }

    public ClueCollectorConfig getClueCollectorConfig() {
        return clueCollectorConfig;
    }

    /**
     * Builds the initial clues for a tameable-victim investigation.
     * <p>
     * Note: only supported when the tameable has an owner UUID.
     */
    public @NotNull CompletableFuture<MurderInvestigation> createInvestigation(
            @NotNull Tameable victim,
            @NotNull Location atCrimeLocation,
            @NotNull TimestampDto timeOfDeath,
            @NotNull FightDto fight
    ) {

        UUID investigationUniqueIdentifier = UUID.randomUUID();
        List<Clue<?>> clues = new ArrayList<>();

        EntityCorpse<?> corpse = createCorpse(investigationUniqueIdentifier, victim, atCrimeLocation, timeOfDeath);
        clues.add(corpse);

        List<EvidenceItem> evidenceItems = collectEvidenceFromFight(fight, victim.getUniqueId());

        return addItemEvidenceClues(
                clues,
                investigationUniqueIdentifier,
                atCrimeLocation,
                evidenceItems
        ).thenCompose(_ -> {
            if (!hasItemClues(clues)) {
                logEvidencelessFight(victim.getUniqueId(), fight, evidenceItems);
                return CompletableFuture.completedFuture(null);
            }
            return plugin.getMurderInvestigationFactory().create(investigationUniqueIdentifier, victim, atCrimeLocation, fight, clues, corpse);
        });
    }

    /**
     * Whether anything beyond the corpse made it into the clue list.
     */
    private static boolean hasItemClues(@NotNull List<Clue<?>> clues) {
        return clues.stream().anyMatch(clue -> clue instanceof ItemClue);
    }

    /**
     * Reports a fight that produced no evidence, and therefore no case.
     * <p>
     * Only reachable for real fights - deaths without a perpetrator are dropped silently by the
     * death listener before any clue building starts, and that silence is correct. Getting here
     * means a player was attacked by somebody and still nothing became an item clue: an
     * uninvestigable case, which is refused rather than opened, and worth a loud line because it
     * should never happen - every attack that carried an item is supposed to match at least a
     * driven-clue fallback. The most likely legitimate trigger is a kill with completely empty
     * hands, which produces no evidence bytes at all; if this line shows up for those, the fix is a
     * driven clue for bare-handed attacks, not silencing the log.
     */
    private void logEvidencelessFight(@NotNull UUID victimId, @NotNull FightDto fight, @NotNull List<EvidenceItem> evidenceItems) {
        StyledLog.entry("Investigations", "A fight produced no evidence, so no case was opened")
                .field("victim", victimId)
                .field("fight", fight.getFightUniqueIdentifier())
                .field("attacks", fight.getAttacks().size())
                .field("evidence_items", evidenceItems.size())
                .field("available_driven_clues", plugin.getDrivenItemClueManager().getActiveClues().size())
                .error(plugin.getComponentLogger());
    }

    private boolean hasBytes(byte[] bytes) {
        return bytes != null && bytes.length > 0;
    }

    /**
     * The items that become clues at the scene: the ones swung in the exchange this death was about.
     * <p>
     * Read off the whole fight, a stranger's sword from a separate scuffle nearby was laid out at
     * the victim's crime scene and tagged with an attacker the case does not name. The crime scene
     * itself was narrowed to this exchange and the clues were not, which is why weapons had to fall
     * back to a generic item so often.
     *
     * @param fight the fight the death happened in
     * @param victimUniqueIdentifier whose death this evidence belongs to
     */
    private @NotNull List<EvidenceItem> collectEvidenceFromFight(@NonNull FightDto fight, @NotNull UUID victimUniqueIdentifier) {
        List<EvidenceItem> evidence = new ArrayList<>();
        for (AttackDto attack : CaseAttribution.attacksInvolving(fight, victimUniqueIdentifier)) {
            if (attack instanceof ProjectileAttackDto pad) {
                // A gun is a projectile attack whose weapon carries a firearms title. Its clue is
                // a casing, not an arrow, and it has no projectile item to leave behind.
                AttackType type = Firearms.isFirearm(pad.getWeaponBytes()) ? AttackType.FIREARM : AttackType.PROJECTILE;
                if (hasBytes(pad.getWeaponBytes())) {
                    evidence.add(new EvidenceItem(pad.getAttackerUniqueIdentifier(), pad.getWeaponBytes(), type));
                }
                if (hasBytes(pad.getProjectileBytes())) {
                    evidence.add(new EvidenceItem(pad.getAttackerUniqueIdentifier(), pad.getProjectileBytes(), type));
                }
            } else if (attack instanceof WeaponAttackDto wad) {
                if (hasBytes(wad.getWeaponBytes())) {
                    evidence.add(new EvidenceItem(wad.getAttackerUniqueIdentifier(), wad.getWeaponBytes(), AttackType.MELEE));
                }
            }
        }
        return evidence;
    }

    public @NotNull CompletableFuture<Void> addItemEvidenceClues(
            @NotNull List<Clue<?>> clues,
            @NotNull UUID investigationUniqueIdentifier,
            @NotNull Location clueLocation,
            @NotNull List<EvidenceItem> evidenceItems
    ) {

        CompletableFuture<Void> loadedFuture = plugin.getDrivenItemClueManager().getLoadedFuture();

        // If data is already loaded (or the future is null), process immediately
        if (loadedFuture == null || loadedFuture.isDone()) {
            processEvidenceClues(clues, investigationUniqueIdentifier, clueLocation, evidenceItems, plugin);
            return CompletableFuture.completedFuture(null);
        }

        CompletableFuture<Void> completionFuture = new CompletableFuture<>();

        loadedFuture.thenRun(() -> plugin.getServer().getScheduler().runTask(plugin, () -> {
            try {
                processEvidenceClues(clues, investigationUniqueIdentifier, clueLocation, evidenceItems, plugin);
                completionFuture.complete(null);
            } catch (Exception e) {
                StyledLog.error(plugin.getComponentLogger(),
                        Component.text()
                                .append(Component.text("Error processing evidence clues: ", NamedTextColor.RED))
                                .append(Component.text(e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName(), NamedTextColor.YELLOW))
                                .build(),
                        e
                );
                completionFuture.completeExceptionally(e);
            }
        }));

        return completionFuture;
    }

    private void processEvidenceClues(@NotNull List<Clue<?>> clues,
                                      @NotNull UUID investigationUniqueIdentifier,
                                      @NotNull Location clueLocation,
                                      @NotNull List<EvidenceItem> evidenceItems,
                                      @NotNull HomelandSecurity plugin) {

        int amount = clueCollectorConfig.maxItemClues();
        Collection<DrivenItemClue> availableClues = plugin.getDrivenItemClueManager().getActiveClues();

        // Per-item tracing lived here; the death listener now reports the finished case in one line.
        // What remains are the warnings, which are about evidence that failed to become a clue.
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
                StyledLog.warn(plugin.getComponentLogger(),
                        Component.text("Could not parse material name from evidence bytes", NamedTextColor.RED)
                );
                continue;
            }

            Material material = resolveMaterial(materialName);
            if (material == null) {
                StyledLog.warn(plugin.getComponentLogger(),
                        Component.text()
                                .append(Component.text("Could not match material: ", NamedTextColor.GRAY))
                                .append(Component.text(materialName, NamedTextColor.RED))
                                .build()
                );
                continue;
            }

            List<DrivenItemClue> matchingClues;
            String matchingStage = "strict";

            // Strict
            matchingClues = new ArrayList<>(availableClues.stream().filter(clue -> (
                    (clue.getTriggerMaterials().contains(material) || clue.getTriggerMaterials().isEmpty())
            ) && clue.getTriggerAttackType() == evidence.attackType ).toList());

            // Fallback 1
            if (matchingClues.isEmpty()) {
                matchingStage = "material-only";
                matchingClues = new ArrayList<>(availableClues.stream().filter(clue -> (
                        clue.getTriggerMaterials().contains(material) || clue.getTriggerMaterials().isEmpty()
                )).toList());
            }

            // Fallback 2
            if (matchingClues.isEmpty()) {
                matchingStage = "attack-only";
                matchingClues = new ArrayList<>(availableClues.stream().filter(clue -> (
                        clue.getTriggerAttackType() == evidence.attackType
                )).toList());
            }

            // Fallback 3
            if (matchingClues.isEmpty()) {
                matchingStage = "generic";
                matchingClues = new ArrayList<>(availableClues.stream().filter(clue -> clue.getTriggerMaterials().isEmpty()).toList());
            }

            if(matchingClues.isEmpty()) {
                StyledLog.warn(plugin.getComponentLogger(),
                        Component.text()
                                .append(Component.text("No matching driven clues for material ", NamedTextColor.GRAY))
                                .append(Component.text(material.name().toLowerCase(), NamedTextColor.RED))
                                .append(Component.text(" & attack ", NamedTextColor.GRAY))
                                .append(Component.text(evidence.attackType.name().toLowerCase(), NamedTextColor.RED))
                                .append(Component.text(" (stage: ", NamedTextColor.GRAY))
                                .append(Component.text(matchingStage, NamedTextColor.DARK_GRAY))
                                .append(Component.text(", total available: ", NamedTextColor.GRAY))
                                .append(Component.text(availableClues.size(), NamedTextColor.YELLOW))
                                .append(Component.text(")", NamedTextColor.GRAY))
                                .build()
                );
                continue;
            }

            DrivenItemClue selectedClue = matchingClues.get(ThreadLocalRandom.current().nextInt(matchingClues.size()));

            clues.add(
                    selectedClue.buildItemClue(
                            evidence.owner,
                            clueLocation,
                            investigationUniqueIdentifier
                    )
            );
        }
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

    private @NotNull PlayerCorpse createCorpse(
            @NotNull UUID investigationUniqueIdentifier,
            @NotNull Player victim,
            @NotNull Location location,
            @NotNull TimestampDto timeOfDeath
    ) {
        UUID corpseId = UUID.randomUUID();
        return new PlayerCorpseImp(victim, investigationUniqueIdentifier, corpseId, location, timeOfDeath, plugin);
    }

    private @NotNull TameableCorpse createCorpse(
            @NotNull UUID investigationUniqueIdentifier,
            @NotNull Tameable victim,
            @NotNull Location location,
            @NotNull TimestampDto timeOfDeath
    ) {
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
