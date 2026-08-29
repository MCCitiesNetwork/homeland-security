package net.democracycraft.homelandSecurity.internal.gameplay.investigation.clues.corpse.entity;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.data.TimestampDto;
import net.democracycraft.homelandSecurity.api.data.investigation.clues.corpse.EntityCorpseDto;
import net.democracycraft.homelandSecurity.api.gameplay.corpse.EntityCorpse;
import net.democracycraft.homelandSecurity.api.util.KeyedDescribable;
import net.democracycraft.homelandSecurity.api.util.npc.NPC;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.clues.corpse.CorpseImp;
import net.democracycraft.homelandSecurity.internal.util.DescribableImp;
import net.democracycraft.homelandSecurity.internal.util.KeyedDescribableImp;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;

import java.util.Locale;
import java.util.UUID;

public abstract class EntityCorpseImp<EntityCorpseDataType extends EntityCorpseDto>
        extends CorpseImp<EntityCorpseDataType>
        implements EntityCorpse<EntityCorpseDataType>  {

    private final @NotNull  EntityType entityType;
    private final @NotNull  UUID entityUniqueIdentifier;
    private final @NotNull KeyedDescribable keyedDescribable;
    protected final Class<? extends Entity> entityClass;
    private final NPC npc;

    public EntityCorpseImp(
            @NotNull UUID investigationUniqueIdentifier,
            @NotNull EntityType entityType,
            @NotNull UUID entityUniqueIdentifier,
            @NotNull UUID corpseUniqueIdentifier,
            @NotNull TimestampDto timeOfDeath,
            @NotNull Location location,
            @NotNull NPC npc
    ) {
        super(investigationUniqueIdentifier, corpseUniqueIdentifier, entityUniqueIdentifier, timeOfDeath, location);
        this.npc = npc;
        this.entityType = entityType;
        this.entityUniqueIdentifier = entityUniqueIdentifier;
        keyedDescribable = defineKeyedDescribable(Component.text(entityType.name()));
        this.entityClass = entityType.getEntityClass();
    }

    public EntityCorpseImp(
            @NotNull UUID investigationUniqueIdentifier,
            @NotNull EntityType entityType,
            @NotNull UUID entityUniqueIdentifier,
            @NotNull UUID corpseUniqueIdentifier,
            @NotNull Location corpseLocation,
            @NotNull NPC npc
    ) {
        super(investigationUniqueIdentifier,entityUniqueIdentifier ,corpseUniqueIdentifier , corpseLocation);
        this.npc = npc;
        this.entityType = entityType;
        this.entityUniqueIdentifier = entityUniqueIdentifier;
        keyedDescribable = defineKeyedDescribable(Component.text(entityType.name()));
        this.entityClass = entityType.getEntityClass();
    }

    public EntityCorpseImp(
            @NotNull UUID investigationUniqueIdentifier,
            @NotNull Entity entity,
            UUID corpseUniqueIdentifier,
            @NotNull Location location,
            @NotNull NPC npc
    ) {
        super(investigationUniqueIdentifier, entity.getUniqueId(), corpseUniqueIdentifier, location);
        this.npc = npc;
        this.entityType = entity.getType();
        this.entityUniqueIdentifier = entity.getUniqueId();
        keyedDescribable = defineKeyedDescribable(entity.name());
        this.entityClass = entityType.getEntityClass();
    }

    @Override
    public @NotNull NPC getNPC() {
        return npc;
    }

    @Override
    public @NotNull EntityType getEntityType() {
        return entityType;
    }

    @Override
    public @NotNull UUID getEntityUniqueIdentifier() {
        return entityUniqueIdentifier;
    }

    public @NotNull KeyedDescribable defineKeyedDescribable(@NotNull Component entityName) {
        final KeyedDescribable keyedDescribable;

        // NamespacedKey keys must only contain [a-z0-9_.-/]
        String plain = PlainTextComponentSerializer.plainText().serialize(entityName);
        if (plain.isBlank()) {
            plain = entityType.name();
        }

        NamespacedKey namespacedKey = getNamespacedKey(plain);

        keyedDescribable = new KeyedDescribableImp(
                namespacedKey,
                new DescribableImp(entityName, entityName.append(Component.text(" Corpse")))
        );
        return keyedDescribable;
    }

    @Contract("_ -> new")
    private @NotNull NamespacedKey getNamespacedKey(@NotNull String plain) {
        String normalized = plain.toLowerCase(Locale.ROOT)
                .replace(' ', '_')
                .replaceAll("[^a-z0-9_.-/]", "");

        // Ensure non-empty key part
        if (normalized.isBlank()) {
            normalized = entityType.name().toLowerCase(Locale.ROOT);
        }

        // Keep it reasonably short to avoid exceeding NamespacedKey limits.
        if (normalized.length() > 64) {
            normalized = normalized.substring(0, 64);
        }

        return new NamespacedKey(HomelandSecurity.getInstance(), "corpse_" + normalized);
    }

    @Override
    public @NotNull KeyedDescribable getKeyedDescribable() {
        return keyedDescribable;
    }
}
