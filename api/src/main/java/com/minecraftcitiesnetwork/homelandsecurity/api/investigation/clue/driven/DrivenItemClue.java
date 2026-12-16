package com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.driven;

import com.minecraftcitiesnetwork.homelandsecurity.api.data.DtoMutable;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AttackType;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.ItemClue;
import org.bukkit.Location;
import org.bukkit.Material;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.UUID;

public interface DrivenItemClue extends DrivenItem, DtoMutable<DrivenItemClueDto> {
    @NotNull List<Material> triggerMaterials();

    @NotNull AttackType triggerAttackType();

    @NotNull ItemClue buildItemClue(
            @NotNull UUID clueOwnerUniqueIdentifier,
            @NotNull Location location,
            @NotNull UUID investigationUniqueIdentifier
    );
}
