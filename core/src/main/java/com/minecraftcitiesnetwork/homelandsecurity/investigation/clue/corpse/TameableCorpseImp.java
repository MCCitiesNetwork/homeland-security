package com.minecraftcitiesnetwork.homelandsecurity.investigation.clue.corpse;

import org.bukkit.plugin.Plugin;
import java.util.function.Supplier;
import com.minecraftcitiesnetwork.homelandsecurity.api.npc.NPCManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.data.LocationDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.data.TimestampDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.corpse.TameableCorpseDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.corpse.TameableCorpse;
import com.minecraftcitiesnetwork.homelandsecurity.npc.EntityNPCImp;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.DyeColor;
import org.bukkit.Location;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;
import java.util.UUID;

public class TameableCorpseImp extends EntityCorpseImp<TameableCorpseDto> implements TameableCorpse {
    private final @NotNull UUID ownerUniqueIdentifier;
    private final @NotNull Component tameableName;
    private final @Nullable DyeColor collarColor;
    private static final @NotNull String NO_COLLAR = "NONE";

    private final @NotNull TameableCorpseDto data;

    /** A pet with no collar. */
    public TameableCorpseImp(
            @NotNull EntityType entityType,
            @NotNull UUID investigationUniqueIdentifier,
            @NotNull UUID ownerUniqueIdentifier,
            @NotNull UUID entityUniqueIdentifier,
            @NotNull UUID corpseUniqueIdentifier,
            @NotNull TimestampDto timeOfDeath,
            @NotNull Location location,
            @NotNull Component tameableName,
            @NotNull Plugin plugin, @NotNull Supplier<NPCManager> npcManager) {
        super(
                investigationUniqueIdentifier,
                entityType,
                entityUniqueIdentifier,
                corpseUniqueIdentifier,
                timeOfDeath,
                location,
                () -> EntityNPCImp.create(entityType, location, plugin, npcManager)
        );
        this.ownerUniqueIdentifier = ownerUniqueIdentifier;
        this.tameableName = tameableName;
        this.collarColor = null;

        data = createData(
                entityType,
                ownerUniqueIdentifier,
                entityUniqueIdentifier,
                corpseUniqueIdentifier,
                timeOfDeath,
                location,
                tameableName,
                NO_COLLAR
        );
    }

    public TameableCorpseImp(
            @NotNull EntityType entityType,
            @NotNull UUID investigationUniqueIdentifier,
            @NotNull UUID ownerUniqueIdentifier,
            @NotNull UUID entityUniqueIdentifier,
            @NotNull UUID corpseUniqueIdentifier,
            @NotNull TimestampDto timeOfDeath,
            @NotNull Location location,
            @NotNull Component tameableName,
            @NotNull DyeColor collarColor,
            @NotNull Plugin plugin, @NotNull Supplier<NPCManager> npcManager) {
        super(
                investigationUniqueIdentifier,
                entityType,
                entityUniqueIdentifier,
                corpseUniqueIdentifier,
                timeOfDeath,
                location,
                () -> EntityNPCImp.create(entityType, location, plugin, npcManager)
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
                collarColor.name()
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
            @NotNull String collarColorName
    ) {
        String petStringName = PlainTextComponentSerializer
                .plainText().serialize(tameableName);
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
    public @NotNull Optional<DyeColor> collarColor() {
        return Optional.ofNullable(collarColor);
    }

    @Override
    public @NotNull UUID tameableOwnerUniqueIdentifier() {
        return ownerUniqueIdentifier;
    }

    @Override
    public @NotNull Component tameableName() {
        return tameableName;
    }

    @Override
    public void spawn(@NotNull Player player) {
        npc().spawn(player);
    }

    @Override
    public void despawn(@NotNull Player player) {
        spawnedNPC().ifPresent(spawned -> spawned.despawn(player));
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
