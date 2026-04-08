package net.democracycraft.homelandSecurity.api.driven;

import net.democracycraft.homelandSecurity.api.data.DtoMutable;
import net.democracycraft.homelandSecurity.api.data.damage.AttackType;
import net.democracycraft.homelandSecurity.api.data.driven.DrivenItemClueDto;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.ItemClue;
import net.democracycraft.homelandSecurity.internal.driven.DrivenItemClueImp;
import org.bukkit.Location;
import org.bukkit.Material;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.UUID;

public interface DrivenItemClue extends DrivenItem, DtoMutable<DrivenItemClueDto> {
    @NotNull List<Material> getTriggerMaterials();

    @NotNull AttackType getTriggerAttackType();

    @NotNull ItemClue buildItemClue(
            @NotNull UUID clueOwnerUniqueIdentifier,
            @NotNull Location location,
            @NotNull UUID investigationUniqueIdentifier
    );

    @NotNull
    @Contract(value = "_ -> new")
    static DrivenItemClue from(@NotNull DrivenItemClueDto dto) {
        return new DrivenItemClueImp(dto);
    }
}
