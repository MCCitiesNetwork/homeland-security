package com.minecraftcitiesnetwork.homelandsecurity.npc;

import org.bukkit.plugin.Plugin;
import java.util.function.Supplier;
import com.minecraftcitiesnetwork.homelandsecurity.api.npc.NPCManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.npc.EntityNPC;
import com.minecraftcitiesnetwork.homelandsecurity.util.HomelandSecurityNamespacedKey;
import org.bukkit.Location;
import org.bukkit.entity.Cat;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Sittable;
import org.bukkit.entity.Tameable;
import org.bukkit.persistence.PersistentDataType;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;
import java.util.function.Consumer;

public class EntityNPCImp<Type extends Entity> extends NPCImp implements EntityNPC<Type> {

    /** Null only for a type with no entity class, which fails when the first spawn is asked of the world. */
    private final @NotNull Class<Type> entityClass;

    /** What the subclass makes of the entity, applied before it enters the world and on every rebuild. */
    private final @NotNull Consumer<? super Type> dress;

    /** Where the NPC is registered, and registered again under its new UUID when its entity is rebuilt. */
    private final @NotNull Supplier<NPCManager> npcManager;

    private @NotNull Type entity;

    private boolean destroyed;

    /** An NPC of {@code entityType} at {@code location}, in the world and registered with the manager. */
    public static <Type extends Entity> @NotNull EntityNPCImp<Type> create(
            @NotNull EntityType entityType,
            @NotNull Location location,
            @NotNull Plugin plugin, @NotNull Supplier<NPCManager> npcManager
    ) {
        return registered(new EntityNPCImp<>(location, plugin, npcManager,
                EntityNPCImp.<Type>captureEntityClass(entityType), _ -> {}));
    }

    /**
     * Registers {@code npc} with the manager, once it is fully built: a constructor that registered
     * would hand the manager an object whose subclass had not finished building it.
     */
    protected static <N extends EntityNPCImp<?>> @NotNull N registered(@NotNull N npc) {
        // A private field cannot be read through the type variable, only through the class itself.
        EntityNPCImp<?> built = npc;
        built.npcManager.get().addNPC(npc);
        return npc;
    }

    /** Spawns the entity; the NPC is registered by whoever builds it, through {@link #registered}. */
    protected EntityNPCImp(
            @NotNull Location location,
            @NotNull Plugin plugin, @NotNull Supplier<NPCManager> npcManager,
            @NotNull Class<Type> entityClass,
            @NotNull Consumer<? super Type> dress
    ) {
        super(plugin, location);
        this.npcManager = npcManager;
        this.entityClass = entityClass;
        this.dress = dress;
        this.entity = spawnEntity();
    }

    /**
     * Never saved with the chunk: the corpse is rebuilt from the database, so a saved copy would
     * come back beside the new one after every restart. Unsaved, the entity is gone whenever its
     * chunk unloads or anything removes it, and {@link #spawn} builds it again.
     */
    private @NotNull Type spawnEntity() {
        return world.spawn(location, entityClass, spawned -> {
            spawned.setVisibleByDefault(false);
            spawned.setPersistent(false);
            spawned.getPersistentDataContainer().set(
                    HomelandSecurityNamespacedKey.ENTITY_NPC.key(),
                    PersistentDataType.BOOLEAN,
                    true
            );

            if (spawned instanceof LivingEntity livingEntity) {
                livingEntity.setAI(false);
                livingEntity.setCollidable(false);
                livingEntity.setGravity(false);
                livingEntity.setInvulnerable(true);
                livingEntity.setSilent(true);

                if (livingEntity instanceof Tameable) {
                    applyRestingPose(livingEntity);
                }
            }

            dress.accept(spawned);
        });
    }

    /**
     * Whether the entity is in the world, building it again first if it has gone and its chunk is
     * loaded. Its UUID changes with the rebuild, so it is registered again under the new one, and
     * everybody it was shown to sees the new one.
     */
    private boolean ensureEntity() {
        if (entity.isValid()) {
            return true;
        }
        if (destroyed || !world.isChunkLoaded(location.getBlockX() >> 4, location.getBlockZ() >> 4)) {
            return false;
        }

        npcManager.get().removeNPC(this);
        entity = spawnEntity();
        npcManager.get().addNPC(this);

        for (UUID viewer : viewers) {
            Player player = plugin.getServer().getPlayer(viewer);
            if (player != null) {
                player.showEntity(plugin, entity);
            }
        }
        return true;
    }

    @Override
    public @NotNull Type entity() {
        return entity;
    }


    @Override
    public @NotNull UUID uniqueIdentifier() {
        return entity.getUniqueId();
    }

    @Override
    public void spawn(@NotNull Player player) {
        viewers.add(player.getUniqueId());
        if (plugin.isEnabled() && ensureEntity()) {
            player.showEntity(plugin, entity);
        }
    }

    @Override
    public void despawn(@NotNull Player player) {
        viewers.remove(player.getUniqueId());
        if (plugin.isEnabled()) {
            player.hideEntity(plugin, entity);
        }
    }

    /**
     * Best-effort resting pose for a pet corpse, per what each species' API actually offers:
     * cats lie down, sitters (wolf, parrot, camel - the camel's sit is its folded resting
     * stance) sit, and the rest of the tameables - the horse family and the llamas - have no
     * resting pose in the API at all and stay standing.
     * <p>
     * Species flags only, never the generic entity Pose: most mobs have no client rendering for
     * poses like sleeping or dying, so setting one would change nothing on screen.
     */
    private static void applyRestingPose(@NotNull LivingEntity livingEntity) {
        switch (livingEntity) {
            case Cat cat -> {
                cat.setLyingDown(true);
                cat.setHeadUp(false);
            }
            case Sittable sittable -> sittable.setSitting(true);
            default -> {
                // Standing is the best the API offers for this species.
            }
        }
    }

    @Override
    public void destroy() {
        // Remembered so a later spawn call cannot build the body back.
        destroyed = true;
        viewers.clear();
        entity.remove();
        npcManager.get().removeNPC(this);
    }

    @Contract(pure = true)
    @SuppressWarnings("unchecked")
    private static <T extends Entity> @NotNull Class<T> captureEntityClass(@NotNull EntityType entityType) {
        Class<T> entityClass = (Class<T>) entityType.getEntityClass();
        if (entityClass == null) {
            throw new IllegalArgumentException(entityType + " has no entity to spawn");
        }
        return entityClass;
    }
}
