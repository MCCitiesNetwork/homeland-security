package com.minecraftcitiesnetwork.homelandsecurity.investigation.clue.corpse;

import com.minecraftcitiesnetwork.homelandsecurity.util.HomelandSecurityNamespacedKey;
import com.minecraftcitiesnetwork.homelandsecurity.api.data.TimestampDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.corpse.EntityCorpseDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.corpse.EntityCorpse;
import com.minecraftcitiesnetwork.homelandsecurity.api.util.KeyedDescribable;
import com.minecraftcitiesnetwork.homelandsecurity.api.npc.NPC;
import com.minecraftcitiesnetwork.homelandsecurity.api.util.SimpleDescribable;
import com.minecraftcitiesnetwork.homelandsecurity.api.util.SimpleKeyedDescribable;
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
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

public abstract class EntityCorpseImp<EntityCorpseDataType extends EntityCorpseDto>
        extends CorpseImp<EntityCorpseDataType>
        implements EntityCorpse<EntityCorpseDataType>  {

    private final @NotNull  EntityType entityType;
    private final @NotNull  UUID entityUniqueIdentifier;
    private final @NotNull KeyedDescribable entityKeyedDescribable;
    protected final @Nullable Class<? extends Entity> entityClass;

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
        entityKeyedDescribable = defineKeyedDescribable(Component.text(entityType.name()));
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
        entityKeyedDescribable = defineKeyedDescribable(Component.text(entityType.name()));
        this.entityClass = entityType.getEntityClass();
    }

    public EntityCorpseImp(
            @NotNull UUID investigationUniqueIdentifier,
            @NotNull Entity entity,
            @NotNull UUID corpseUniqueIdentifier,
            @NotNull Location location,
            @NotNull Supplier<NPC> npcFactory
    ) {
        super(investigationUniqueIdentifier, entity.getUniqueId(), corpseUniqueIdentifier, location);
        this.npcFactory = npcFactory;
        this.entityType = entity.getType();
        this.entityUniqueIdentifier = entity.getUniqueId();
        entityKeyedDescribable = defineKeyedDescribable(entity.name());
        this.entityClass = entityType.getEntityClass();
    }

    /**
     * The corpse's NPC, built on first use. Only the spawn path should call this while the NPC is
     * absent: building it puts the body into the world's bookkeeping. Passive readers use
     * {@link #spawnedNPC()}.
     */
    @Override
    public @NotNull NPC npc() {
        if (npc == null) {
            npc = npcFactory.get();
        }
        return npc;
    }

    @Override
    public @NotNull Optional<NPC> spawnedNPC() {
        return Optional.ofNullable(npc);
    }

    @Override
    public boolean isSpawnedAs(@NotNull NPC candidate) {
        return npc == candidate;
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
    public @NotNull EntityType entityType() {
        return entityType;
    }

    @Override
    public @NotNull UUID entityUniqueIdentifier() {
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

        keyedDescribable = new SimpleKeyedDescribable(
                namespacedKey,
                new SimpleDescribable(entityName, entityName.append(Component.text(" Corpse")))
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

        return HomelandSecurityNamespacedKey.of("corpse_" + normalized);
    }

    @Override
    public @NotNull KeyedDescribable keyedDescribable() {
        return entityKeyedDescribable;
    }
}
