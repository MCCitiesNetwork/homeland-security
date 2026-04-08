package net.democracycraft.homelandSecurity.internal.data.driven;

import net.democracycraft.democracyLib.api.config.ConfigValue;
import net.democracycraft.democracyLib.api.config.Configurable;
import net.democracycraft.homelandSecurity.api.data.driven.DrivenItemClueDto;
import net.democracycraft.homelandSecurity.api.data.driven.DrivenItemDto;
import net.democracycraft.homelandSecurity.api.driven.DrivenItemClue;
import net.democracycraft.homelandSecurity.internal.driven.DrivenItemClueImp;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jspecify.annotations.NonNull;

import java.util.Collections;
import java.util.List;

@Configurable(name = "GeneratedDrivenItemClue")
public class DrivenItemClueDtoImp extends DrivenItemDtoImp implements DrivenItemClueDto {

    @ConfigValue(fieldName = "trigger-attack-type", comment = "The type of attack that triggers this clue.")
    private final String triggerAttackType;

    @ConfigValue(fieldName = "trigger-materials", comment = "The materials that can trigger this clue when used in an attack, if null, any material can trigger it.")
    private final List<String> triggerMaterials;

    public DrivenItemClueDtoImp(
            @Nullable String nexoIdentifier,
            @Nullable String itemMaterial,
            @Nullable String itemNameMiniMessage,
            @Nullable List<String> itemLoreMiniMessage,
            boolean enchanted,
            @Nullable List<String> customModelDataComponentStrings,
            @NotNull String triggerAttackType,
            @Nullable List<String> triggerMaterials,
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
        this.triggerMaterials = triggerMaterials != null ? triggerMaterials : Collections.emptyList();
    }

    public DrivenItemClueDtoImp(
            @NotNull DrivenItemDto drivenItemDto,
            @Nullable String nexoIdentifier,
            @NotNull String triggerAttackType,
            @Nullable List<String> triggerMaterials,
            @Nullable List<String> customModelDataComponentStrings,
            @NotNull String namespace,
            @NotNull String key
    ) {
        super(
                nexoIdentifier,
                drivenItemDto.getItemMaterial(),
                drivenItemDto.getItemNameMiniMessage(),
                drivenItemDto.getItemLoreMiniMessage(),
                drivenItemDto.isEnchanted(),
                customModelDataComponentStrings,
                namespace,
                key
        );

        this.triggerMaterials = triggerMaterials != null ? triggerMaterials : Collections.emptyList();
        this.triggerAttackType = triggerAttackType;
    }

    public DrivenItemClueDtoImp(@NonNull GeneratedDrivenItemClue generated) {
        super(
                generated.getNexoIdentifier(),
                generated.getItemMaterial(),
                generated.getItemNameMiniMessage(),
                generated.getItemLoreMiniMessage(),
                generated.isEnchanted(),
                generated.getCustomModelDataComponentStrings(),
                generated.getNamespace(),
                generated.getKey()
        );
        this.triggerAttackType = generated.getTriggerAttackType();
        List<String> mats = generated.getTriggerMaterials();
        this.triggerMaterials = mats != null ? mats : Collections.emptyList();
    }

    @Override
    public @NotNull List<String> getTriggerMaterials() {
        return triggerMaterials;
    }

    @Override
    public @NonNull String getTriggerAttackType() {
        return triggerAttackType;
    }

    @Override
    public @NotNull DrivenItemClue toDrivenItemClue() {
        return new DrivenItemClueImp(this);
    }
}
