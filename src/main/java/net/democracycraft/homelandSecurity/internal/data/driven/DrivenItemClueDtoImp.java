package net.democracycraft.homelandSecurity.internal.data.driven;

import net.democracycraft.homelandSecurity.api.data.driven.DrivenItemClueDto;
import net.democracycraft.homelandSecurity.api.data.driven.DrivenItemDto;
import net.democracycraft.homelandSecurity.api.driven.DrivenItemClue;
import net.democracycraft.homelandSecurity.internal.driven.DrivenItemClueImp;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jspecify.annotations.NonNull;

import java.util.Collections;
import java.util.List;

@SuppressWarnings("serial")
public class DrivenItemClueDtoImp extends DrivenItemDtoImp implements DrivenItemClueDto {

    private final String triggerAttackType;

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

    public DrivenItemClueDtoImp(@NonNull DrivenItemClueSettings generated) {
        super(
                generated.nexoIdentifier(),
                generated.itemMaterial(),
                generated.itemNameMiniMessage(),
                generated.itemLoreMiniMessage(),
                generated.enchanted(),
                generated.customModelDataComponentStrings(),
                generated.namespace(),
                generated.key()
        );
        this.triggerAttackType = generated.triggerAttackType();
        List<String> mats = generated.triggerMaterials();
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
