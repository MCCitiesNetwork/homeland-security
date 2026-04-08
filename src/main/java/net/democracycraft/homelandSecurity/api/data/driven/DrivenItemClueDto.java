package net.democracycraft.homelandSecurity.api.data.driven;

import net.democracycraft.homelandSecurity.api.driven.DrivenItemClue;
import net.democracycraft.homelandSecurity.internal.data.driven.DrivenItemClueDtoImp;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;

import java.util.List;

public interface DrivenItemClueDto extends DrivenItemDto {

    @NotNull List<String> getTriggerMaterials();

    @NotNull String getTriggerAttackType();

    @NotNull DrivenItemClue toDrivenItemClue();


    @Contract(value = "_,_,_,_,_,_ -> new")
    @NotNull static DrivenItemClueDto of(
            @NotNull DrivenItemDto baseDto,
            @NotNull String triggerAttackType,
            @NotNull List<String> triggerMaterials,
            @NotNull List<String> customModelDataComponentStrings,
            @NotNull String namespace,
            @NotNull String key
    ) {
        return new DrivenItemClueDtoImp(
                baseDto,
                baseDto.getNexoIdentifier(),
                triggerAttackType,
                triggerMaterials,
                customModelDataComponentStrings,
                namespace,
                key
                );
    }

}
