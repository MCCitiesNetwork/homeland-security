package com.minecraftcitiesnetwork.homelandsecurity.investigation.clue.driven;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.driven.DrivenItemClueDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.driven.DrivenItemDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.driven.DrivenItemClue;
import org.jetbrains.annotations.NotNull;

import java.util.List;

@SuppressWarnings("serial")
public class DrivenItemClueDtoImp extends DrivenItemDtoImp implements DrivenItemClueDto {

    private final @NotNull String triggerAttackType;

    private final @NotNull List<String> triggerMaterials;

    public DrivenItemClueDtoImp(
            @NotNull String nexoIdentifier,
            @NotNull String itemMaterial,
            @NotNull String itemNameMiniMessage,
            @NotNull List<String> itemLoreMiniMessage,
            boolean enchanted,
            @NotNull List<String> customModelDataComponentStrings,
            @NotNull String triggerAttackType,
            @NotNull List<String> triggerMaterials,
            @NotNull String namespace,
            @NotNull String key
    ) {
        super(
                nexoIdentifier,
                itemMaterial,
                itemNameMiniMessage,
                itemLoreMiniMessage,
                enchanted,
                customModelDataComponentStrings,
                namespace,
                key
        );
        this.triggerAttackType = triggerAttackType;
        this.triggerMaterials = triggerMaterials;
    }

    public DrivenItemClueDtoImp(
            @NotNull DrivenItemDto drivenItemDto,
            @NotNull String nexoIdentifier,
            @NotNull String triggerAttackType,
            @NotNull List<String> triggerMaterials,
            @NotNull List<String> customModelDataComponentStrings,
            @NotNull String namespace,
            @NotNull String key
    ) {
        super(
                nexoIdentifier,
                drivenItemDto.itemMaterial().orElse(""),
                drivenItemDto.itemNameMiniMessage().orElse(""),
                drivenItemDto.itemLoreMiniMessage(),
                drivenItemDto.isEnchanted(),
                customModelDataComponentStrings,
                namespace,
                key
        );

        this.triggerMaterials = triggerMaterials;
        this.triggerAttackType = triggerAttackType;
    }

    /**
     * Built from a clue file's settings, after the keys are checked, so a missing one is named before
     * anything else is. A key the file lacks reads as blank in the settings, and a
     * plain item that lacks a material or name is refused, as it always was. A clue with no namespace,
     * key or attack type cannot be told apart or triggered, and is refused. A clue cannot be a Nexo
     * item: {@link #toDrivenItemClue()} refuses one.
     *
     * @param generated the clue file's settings
     * @return the clue
     * @throws IllegalArgumentException if a key the clue cannot work without is blank or missing
     */
    public static @NotNull DrivenItemClueDtoImp of(@NotNull DrivenItemClueSettings generated) {
        checked(generated);
        return new DrivenItemClueDtoImp(generated);
    }

    private DrivenItemClueDtoImp(@NotNull DrivenItemClueSettings generated) {
        super(
                generated.nexoIdentifier(),
                DrivenItemDtoImp.presentUnlessNexo(generated::itemMaterial, generated::nexoIdentifier, "item-material",
                        generated.namespace(), generated.key()),
                DrivenItemDtoImp.presentUnlessNexo(generated::itemNameMiniMessage, generated::nexoIdentifier, "item-name-mini-message",
                        generated.namespace(), generated.key()),
                generated.itemLoreMiniMessage(),
                generated.enchanted(),
                generated.customModelDataComponentStrings(),
                generated.namespace(),
                generated.key()
        );
        this.triggerAttackType = generated.triggerAttackType();
        this.triggerMaterials = generated.triggerMaterials();
    }

    /** The settings, once each key a clue cannot work without is known to be written. */
    private static @NotNull DrivenItemClueSettings checked(@NotNull DrivenItemClueSettings settings) {
        written(settings.namespace(), "namespace", "the group the clue belongs to, such as 'driven-clues'");
        written(settings.key(), "key", "a name for the clue unique in its namespace, such as 'casing'");
        written(settings.triggerAttackType(), "trigger-attack-type", "the attack that leaves it, such as 'FIREARM'");
        return settings;
    }

    private static void written(@NotNull String value, @NotNull String key, @NotNull String fix) {
        if (value.isBlank()) {
            throw new IllegalArgumentException("'" + key + "' is blank or missing. Write " + fix + ".");
        }
    }

    @Override
    public @NotNull List<String> triggerMaterials() {
        return triggerMaterials;
    }

    @Override
    public @NotNull String triggerAttackType() {
        return triggerAttackType;
    }

    /**
     * The clue this describes. A clue's item is always built from its material, name and lore, and
     * never from Nexo, so a clue that names a Nexo item is refused rather than built with no item.
     */
    @Override
    public @NotNull DrivenItemClue toDrivenItemClue() {
        if (nexoIdentifier().isPresent()) {
            throw new IllegalArgumentException("'nexo-identifier' is set, but a driven clue's item is always built from "
                    + "'item-material', 'item-name-mini-message' and 'item-lore-mini-message', not from Nexo. Leave "
                    + "'nexo-identifier' empty and write 'item-material', such as 'GOLD_NUGGET'.");
        }
        return new DrivenItemClueImp(this);
    }
}
