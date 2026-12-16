package com.minecraftcitiesnetwork.homelandsecurity.investigation.clue.driven;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AttackType;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.driven.DrivenItemClue;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.driven.DrivenItemClueDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.ItemClue;
import com.minecraftcitiesnetwork.homelandsecurity.api.util.KeyedDescribable;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.clue.ItemClueImp;
import org.bukkit.Location;
import org.bukkit.Material;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Unmodifiable;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

public class DrivenItemClueImp extends DrivenItemImp implements DrivenItemClue {

    private final @NotNull List<Material> triggerMaterials;

    private final @NotNull AttackType triggerAttackType;

    private final @NotNull DrivenItemClueDto dto;

    public DrivenItemClueImp(@NotNull DrivenItemClueDto dto) {
        super(dto);
        this.triggerMaterials = extractMaterials(dto);
        this.triggerAttackType = AttackType.valueOfIgnoreCase(dto.triggerAttackType())
                .orElseThrow(() -> new IllegalArgumentException("Invalid attack type or triggerMaterial: " + dto.triggerAttackType()));
        this.dto = dto;
    }

    private @NotNull @Unmodifiable List<Material> extractMaterials(@NotNull DrivenItemClueDto dto) {
        return dto.triggerMaterials().stream()
                .map(Material::getMaterial)
                .filter(Objects::nonNull)
                .toList();
    }

    @Override
    public @NotNull List<Material> triggerMaterials() {
        return triggerMaterials;
    }

    @Override
    public @NotNull AttackType triggerAttackType() {
        return triggerAttackType;
    }

    @Override
    public @NotNull ItemClue buildItemClue(
            @NotNull UUID clueOwnerUniqueIdentifier,
            @NotNull Location location,
            @NotNull UUID investigationUniqueIdentifier
    ) {
        // The clue reads from its own authored name-mini-message/description-mini-message, not from
        // the item's display name and first lore line: an item whose lore is empty or written for
        // flavour would otherwise leave the detective with a blank case file entry.
        final KeyedDescribable describable = this.dto.keyedDescribable();

        return new ItemClueImp(
                clueOwnerUniqueIdentifier,
                describable.name(),
                describable.description(),
                this.createItemStack(),
                location,
                investigationUniqueIdentifier,
                this.triggerAttackType()
        );
    }

    @Override
    public @NotNull DrivenItemClueDto toDto() {
        return dto;
    }
}
