package net.democracycraft.homelandSecurity.internal.data.driven;

import net.democracycraft.democracyLib.api.config.ConfigValue;
import net.democracycraft.democracyLib.api.config.Configurable;
import net.democracycraft.homelandSecurity.api.data.driven.DrivenItemClueDto;
import net.democracycraft.homelandSecurity.api.data.driven.DrivenItemDto;
import net.democracycraft.homelandSecurity.api.driven.DrivenItemClue;
import net.democracycraft.homelandSecurity.internal.driven.DrivenItemClueImp;
import org.jetbrains.annotations.NotNull;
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
            @NotNull String itemMaterial,
            @NotNull String itemNameMiniMessage,
            @NotNull List<String> itemLoreMiniMessage,
            boolean enchanted,
            @NotNull String triggerAttackType,
            @NotNull List<String> triggerMaterials,
            @NotNull List<String> customModelDataComponentStrings,
            @NotNull String namespace,
            @NotNull String key
    ) {
        super(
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
            @NonNull DrivenItemDto drivenItemDto,
            @NotNull String triggerAttackType,
            List<String> triggerMaterials,
            @NotNull List<String> customModelDataComponentStrings,
            @NotNull String namespace,
            @NotNull String key
    ) {
        super(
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
    public @NonNull DrivenItemClue toDrivenItemClue() {
        return new DrivenItemClueImp(this);
    }
}
