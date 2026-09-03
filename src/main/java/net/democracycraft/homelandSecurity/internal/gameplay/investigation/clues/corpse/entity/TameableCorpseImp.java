package net.democracycraft.homelandSecurity.internal.gameplay.investigation.clues.corpse.entity;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.data.LocationDto;
import net.democracycraft.homelandSecurity.api.data.TimestampDto;
import net.democracycraft.homelandSecurity.api.data.investigation.clues.corpse.TameableCorpseDto;
import net.democracycraft.homelandSecurity.api.gameplay.corpse.TameableCorpse;
import net.democracycraft.homelandSecurity.internal.util.npc.EntityNPCImp;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.DyeColor;
import org.bukkit.Location;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jspecify.annotations.NonNull;

import java.util.Optional;
import java.util.UUID;

public class TameableCorpseImp extends EntityCorpseImp<TameableCorpseDto> implements TameableCorpse {
    private final UUID ownerUniqueIdentifier;
    private final Component tameableName;
    private final DyeColor collarColor;
    private final TameableCorpseDto data;

    public TameableCorpseImp(
            @NotNull EntityType entityType,
            @NotNull UUID investigationUniqueIdentifier,
            @NotNull UUID ownerUniqueIdentifier,
            @NotNull UUID entityUniqueIdentifier,
            @NotNull UUID corpseUniqueIdentifier,
            @NotNull TimestampDto timeOfDeath,
            @NotNull Location location,
            @NotNull Component tameableName,
            @Nullable DyeColor collarColor,
            @NotNull HomelandSecurity plugin) {
        super(
                investigationUniqueIdentifier,
                entityType,
                entityUniqueIdentifier,
                corpseUniqueIdentifier,
                timeOfDeath,
                location,
                () -> new EntityNPCImp<>(entityType, location, plugin)
        );
        this.ownerUniqueIdentifier = ownerUniqueIdentifier;
        this.tameableName = tameableName;
        this.collarColor = collarColor;

        data = createData(
                entityType,
                ownerUniqueIdentifier,
                entityUniqueIdentifier,
                corpseUniqueIdentifier,
                timeOfDeath,
                location,
                tameableName,
                collarColor
        );
    }

    private @NotNull TameableCorpseDto createData(
            @NotNull EntityType entityType,
            @NotNull  UUID ownerUniqueIdentifier,
            @NotNull UUID entityUniqueIdentifier,
            @NotNull  UUID corpseUniqueIdentifier,
            @NotNull TimestampDto timeOfDeath,
            @NotNull Location location,
            @NotNull Component tameableName,
            @Nullable DyeColor collarColor
    ) {
        String petStringName = PlainTextComponentSerializer
                .plainText().serialize(tameableName);
        String collarColorName = collarColor != null ? collarColor.name() : "NONE";
        return TameableCorpseDto.of(
                investigationUniqueIdentifier,
                ownerUniqueIdentifier,
                corpseUniqueIdentifier,
                timeOfDeath,
                LocationDto.of(location),
                entityUniqueIdentifier,
                entityType.name(),
                petStringName,
                collarColorName
        );
    }

    @Override
    public @NotNull Optional<DyeColor> getCollarColor() {
        return Optional.ofNullable(collarColor);
    }

    @Override
    public @NotNull UUID getTameableOwnerUniqueIdentifier() {
        return ownerUniqueIdentifier;
    }

    @Override
    public @NotNull Component getTameableName() {
        return tameableName;
    }

    @Override
    public void spawn(@NonNull Player player) {
        getNPC().spawn(player);
    }

    @Override
    public void despawn(@NonNull Player player) {
        var spawned = getSpawnedNPC();
        if (spawned == null) {
            return;
        }
        spawned.despawn(player);
    }

    @Override
    public void destroy() {
        destroyNPC();
    }

    @Override
    public @NotNull TameableCorpseDto toDto() {
        return data;
    }
}
