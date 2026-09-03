package net.democracycraft.homelandSecurity.internal.data.config.game.scene;

import net.democracycraft.democracyLib.api.config.ConfigValue;
import net.democracycraft.democracyLib.api.config.Configurable;
import net.democracycraft.homelandSecurity.internal.util.StyledLog;
import net.kyori.adventure.text.logger.slf4j.ComponentLogger;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Tag;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Configurable(name = "GeneratedMurderCrimeSceneConfig")
public class MurderCrimeSceneConfig extends CrimeSceneConfig{

    /**
     * Marks an entry of {@code clue-generation-excluded-blocks} as a block tag rather than a
     * material name.
     */
    private static final String TAG_PREFIX = "#";

    @ConfigValue(fieldName = "clue-generation-radius", comment = "The radius around the crime scene center in which clues can be generated.")
    private final int clueGenerationRadius;
    @ConfigValue(fieldName = "clue-generation-y-tolerance", comment = "Blocks a burial spot may sit ABOVE the crime scene center. Upward only: below the ground the victim stood on means a cave under the scene, out of a surface detective's reach.")
    private final int clueGenerationYTolerance;
    // Transient, like the set it resolves into: a scene config is a Dto, and neither a list of
    // block names nor an EnumSet belongs in that serialized form.
    @ConfigValue(fieldName = "clue-generation-excluded-blocks", comment = "Blocks a clue may never be buried in, on top of the shapes the plugin already refuses (containers, doors and other archeology blocks). Each entry is either a Bukkit Material name (e.g. ANVIL) or a vanilla block tag written with a leading # (e.g. #slabs), which covers every variant in one line. Unknown entries are warned about in console and ignored. Empty allows anything solid.")
    private final transient List<String> clueGenerationExcludedBlocks;
    @ConfigValue(fieldName = "show-clues-to-perpetrators", comment = "Whether a killer standing in the scene of their own murder sees where the clues are buried - the weapons they used among them. Off keeps the scene looking the same to them as to anyone else.")
    private final boolean showCluesToPerpetrators;

    /**
     * The excluded list flattened to materials, so judging a burial spot is one set lookup rather
     * than a tag resolution per candidate block.
     */
    private final transient @NotNull Set<Material> excludedBurialMaterials;

    public MurderCrimeSceneConfig(int sceneSize, int clueGenerationRadius, int clueGenerationYTolerance,
                                  @Nullable List<String> clueGenerationExcludedBlocks,
                                  boolean showCluesToPerpetrators, @NotNull ComponentLogger logger) {
        super(sceneSize);
        this.clueGenerationRadius = clueGenerationRadius;
        this.clueGenerationYTolerance = clueGenerationYTolerance;
        this.clueGenerationExcludedBlocks = clueGenerationExcludedBlocks != null
                ? List.copyOf(clueGenerationExcludedBlocks)
                : List.of();
        this.showCluesToPerpetrators = showCluesToPerpetrators;
        this.excludedBurialMaterials = resolveExcludedMaterials(this.clueGenerationExcludedBlocks, logger);
    }

    public MurderCrimeSceneConfig(@NotNull GeneratedMurderCrimeSceneConfig config, @NotNull ComponentLogger logger){
        this(
                config.getSceneSize(),
                config.getClueGenerationRadius(),
                config.getClueGenerationYTolerance(),
                config.getClueGenerationExcludedBlocks(),
                config.isShowCluesToPerpetrators(),
                logger
        );
    }

    public int getClueGenerationRadius() {
        return clueGenerationRadius;
    }

    public int getClueGenerationYTolerance() {
        return clueGenerationYTolerance;
    }

    /**
     * The excluded blocks exactly as configured, tag entries included. The scene asks
     * {@link #isExcludedBurialBlock(Material)} instead; this is for reporting the file back.
     */
    public @NotNull List<String> getClueGenerationExcludedBlocks() {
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
            @NotNull ComponentLogger logger) {
        if (entries.isEmpty()) {
            return Collections.emptySet();
        }

        Set<Material> resolved = EnumSet.noneOf(Material.class);
        for (String entry : entries) {
            if (entry == null || entry.isBlank()) {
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
    private static @NotNull Set<Material> materialsOfTag(@NotNull String rawKey, @NotNull ComponentLogger logger) {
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
