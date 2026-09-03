package net.democracycraft.homelandSecurity.internal.driven;

import net.democracycraft.homelandSecurity.api.data.damage.AttackType;
import net.democracycraft.homelandSecurity.api.driven.DrivenItemClue;
import net.democracycraft.homelandSecurity.api.data.driven.DrivenItemClueDto;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.ItemClue;
import net.democracycraft.homelandSecurity.api.util.KeyedDescribable;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.clues.ItemClueImp;
import org.bukkit.Location;
import org.bukkit.Material;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Unmodifiable;
import org.jspecify.annotations.NonNull;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

public class DrivenItemClueImp extends DrivenItemImp implements DrivenItemClue {

    private final List<Material> triggerMaterials;

    private final AttackType triggerAttackType;

    private final DrivenItemClueDto dto;

    public DrivenItemClueImp(@NotNull DrivenItemClueDto dto) {
        super(dto);
        this.triggerMaterials = extractMaterials(dto);
        this.triggerAttackType = AttackType.valueOfIgnoreCase(dto.getTriggerAttackType());
        this.dto = dto;
        if (this.triggerAttackType == null ) {
            throw new IllegalArgumentException("Invalid attack type or triggerMaterial: " + dto.getTriggerAttackType());
        }
    }

    private @NotNull @Unmodifiable List<Material> extractMaterials(@NotNull DrivenItemClueDto dto) {
        return dto.getTriggerMaterials().stream()
                .map(Material::getMaterial)
                .filter(Objects::nonNull)
                .toList();
    }

    @Override
    public @NotNull List<Material> getTriggerMaterials() {
        return triggerMaterials;
    }

    @Override
    public @NotNull AttackType getTriggerAttackType() {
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
        final KeyedDescribable describable = this.dto.getKeyedDescribable();

        return new ItemClueImp(
                clueOwnerUniqueIdentifier,
                describable.getName(),
                describable.getDescription(),
                this.createItemStack(),
                location,
                investigationUniqueIdentifier,
                this.getTriggerAttackType()
        );
    }

    @Override
    public @NonNull DrivenItemClueDto toDto() {
        return dto;
    }
}
