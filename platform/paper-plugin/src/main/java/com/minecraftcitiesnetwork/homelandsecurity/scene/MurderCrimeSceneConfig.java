package com.minecraftcitiesnetwork.homelandsecurity.scene;

import com.minecraftcitiesnetwork.homelandsecurity.util.StyledLog;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Tag;
import org.jetbrains.annotations.NotNull;

import java.io.Serial;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.logging.Logger;

public class MurderCrimeSceneConfig extends CrimeSceneConfig{

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * Marks an entry of {@code clue-generation-excluded-blocks} as a block tag rather than a
     * material name.
     */
    private static final @NotNull String TAG_PREFIX = "#";

    private final int clueGenerationRadius;
    private final int clueGenerationYTolerance;
    // Transient, like the set it resolves into: a scene config is a Dto, and neither a list of
    // block names nor an EnumSet belongs in that serialized form.
    private final transient @NotNull List<String> clueGenerationExcludedBlocks;
    private final boolean showCluesToPerpetrators;

    /**
     * The excluded list flattened to materials, so judging a burial spot is one set lookup rather
     * than a tag resolution per candidate block.
     */
    private final transient @NotNull Set<Material> excludedBurialMaterials;

    public MurderCrimeSceneConfig(int sceneSize, int clueGenerationRadius, int clueGenerationYTolerance,
                                  @NotNull List<String> clueGenerationExcludedBlocks,
                                  boolean showCluesToPerpetrators, @NotNull Logger logger) {
        super(sceneSize);
        this.clueGenerationRadius = clueGenerationRadius;
        this.clueGenerationYTolerance = clueGenerationYTolerance;
        this.clueGenerationExcludedBlocks = List.copyOf(clueGenerationExcludedBlocks);
        this.showCluesToPerpetrators = showCluesToPerpetrators;
        this.excludedBurialMaterials = resolveExcludedMaterials(this.clueGenerationExcludedBlocks, logger);
    }

    public MurderCrimeSceneConfig(@NotNull MurderCrimeSceneSettings settings, @NotNull Logger logger){
        this(
                settings.sceneSize(),
                settings.clueGenerationRadius(),
                settings.clueGenerationYTolerance(),
                settings.clueGenerationExcludedBlocks(),
                settings.showCluesToPerpetrators(),
                logger
        );
    }

    public int clueGenerationRadius() {
        return clueGenerationRadius;
    }

    public int clueGenerationYTolerance() {
        return clueGenerationYTolerance;
    }

    /**
     * The excluded blocks exactly as configured, tag entries included. The scene asks
     * {@link #isExcludedBurialBlock(Material)} instead; this is for reporting the file back.
     */
    public @NotNull List<String> clueGenerationExcludedBlocks() {
        return clueGenerationExcludedBlocks;
    }

    /**
     * Whether a clue is forbidden from being buried in this block type.
     *
     * @param material the material of the candidate block
     * @return true when the operator has excluded it, by name or through a tag
     */
    public boolean isExcludedBurialBlock(@NotNull Material material) {
        return excludedBurialMaterials.contains(material);
    }

    public boolean isShowCluesToPerpetrators() {
        return showCluesToPerpetrators;
    }

    /**
     * Flattens the configured entries into the materials they name.
     * <p>
     * A misspelt entry is warned about and skipped rather than failing the load: an excluded block
     * that does not exist costs nothing but a slightly wider choice of burial spots, and a scene
     * that refuses to build would cost a case.
     */
    private static @NotNull Set<Material> resolveExcludedMaterials(
            @NotNull List<String> entries,
            @NotNull Logger logger) {
        if (entries.isEmpty()) {
            return Collections.emptySet();
        }

        Set<Material> resolved = EnumSet.noneOf(Material.class);
        for (String entry : entries) {
            if (entry.isBlank()) {
                continue;
            }

            String trimmed = entry.trim();
            if (trimmed.startsWith(TAG_PREFIX)) {
                resolved.addAll(materialsOfTag(trimmed.substring(TAG_PREFIX.length()), logger));
                continue;
            }

            Material material = Material.matchMaterial(trimmed);
            if (material == null || !material.isBlock()) {
                StyledLog.warn(logger, "MurderCrimeScene",
                        "'" + trimmed + "' in clue-generation-excluded-blocks is not a block material, "
                                + "so it excludes nothing. Clues may still be buried in it.");
                continue;
            }
            resolved.add(material);
        }

        return Collections.unmodifiableSet(resolved);
    }

    /**
     * The block materials carried by one vanilla block tag, or nothing when it names no such tag.
     */
    private static @NotNull Set<Material> materialsOfTag(@NotNull String rawKey, @NotNull Logger logger) {
        NamespacedKey key = NamespacedKey.fromString(rawKey.toLowerCase(Locale.ROOT));
        Tag<Material> tag = key == null ? null : Bukkit.getTag(Tag.REGISTRY_BLOCKS, key, Material.class);

        if (tag == null) {
            StyledLog.warn(logger, "MurderCrimeScene",
                    "'#" + rawKey + "' in clue-generation-excluded-blocks is not a block tag this server "
                            + "knows, so it excludes nothing. Clues may still be buried in those blocks.");
            return Collections.emptySet();
        }

        return tag.getValues();
    }
}
