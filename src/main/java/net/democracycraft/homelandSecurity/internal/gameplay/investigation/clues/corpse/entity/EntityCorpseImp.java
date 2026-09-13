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
import org.jetbrains.annotations.Nullable;

import java.util.Locale;
import java.util.UUID;
import java.util.function.Supplier;

public abstract class EntityCorpseImp<EntityCorpseDataType extends EntityCorpseDto>
        extends CorpseImp<EntityCorpseDataType>
        implements EntityCorpse<EntityCorpseDataType>  {

    private final @NotNull  EntityType entityType;
    private final @NotNull  UUID entityUniqueIdentifier;
    private final @NotNull KeyedDescribable keyedDescribable;
    protected final Class<? extends Entity> entityClass;

    /**
     * Builds the NPC on demand. Creating an NPC is a world act - it registers with the NPC
     * manager, and entity NPCs spawn a real entity - so a corpse constructed for a case whose
     * status keeps no scene must never build one. The factory holds the data captured at death
     * (snapshot, skin, location) and runs only when the scene actually needs the body.
     */
    private final @NotNull Supplier<NPC> npcFactory;
    private @Nullable NPC npc;

    public EntityCorpseImp(
            @NotNull UUID investigationUniqueIdentifier,
            @NotNull EntityType entityType,
            @NotNull UUID entityUniqueIdentifier,
            @NotNull UUID corpseUniqueIdentifier,
            @NotNull TimestampDto timeOfDeath,
            @NotNull Location location,
            @NotNull Supplier<NPC> npcFactory
    ) {
        super(investigationUniqueIdentifier, corpseUniqueIdentifier, entityUniqueIdentifier, timeOfDeath, location);
        this.npcFactory = npcFactory;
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
            @NotNull Supplier<NPC> npcFactory
    ) {
        super(investigationUniqueIdentifier,entityUniqueIdentifier ,corpseUniqueIdentifier , corpseLocation);
        this.npcFactory = npcFactory;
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
            @NotNull Supplier<NPC> npcFactory
    ) {
        super(investigationUniqueIdentifier, entity.getUniqueId(), corpseUniqueIdentifier, location);
        this.npcFactory = npcFactory;
        this.entityType = entity.getType();
        this.entityUniqueIdentifier = entity.getUniqueId();
        keyedDescribable = defineKeyedDescribable(entity.name());
        this.entityClass = entityType.getEntityClass();
    }

    /**
     * The corpse's NPC, built on first use. Only the spawn path should call this while the NPC is
     * absent: building it puts the body into the world's bookkeeping. Passive readers use
     * {@link #getSpawnedNPC()}.
     */
    @Override
    public @NotNull NPC getNPC() {
        if (npc == null) {
            npc = npcFactory.get();
        }
        return npc;
    }

    @Override
    public @Nullable NPC getSpawnedNPC() {
        return npc;
    }

    /**
     * Destroys the NPC if it was ever built, and forgets it so a scene reactivation builds a
     * fresh one from the factory. A corpse whose body never entered the world is a no-op.
     */
    protected final void destroyNPC() {
        if (npc != null) {
            npc.destroy();
            npc = null;
        }
    }

    @Override
    public @NotNull EntityType getEntityType() {
        return entityType;
    }

    @Override
    public @NotNull UUID getEntityUniqueIdentifier() {
        return entityUniqueIdentifier;
    }

    public final @NotNull KeyedDescribable defineKeyedDescribable(@NotNull Component entityName) {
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
