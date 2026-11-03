package net.democracycraft.homelandSecurity.internal.util.npc;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.util.npc.EntityNPC;
import net.democracycraft.homelandSecurity.internal.util.namespace.HomelandSecurityNamespacedKey;
import org.bukkit.Location;
import org.bukkit.entity.*;
import org.bukkit.persistence.PersistentDataType;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;
import java.util.function.Consumer;

public class EntityNPCImp<Type extends Entity> extends NPCImp implements EntityNPC<Type> {

    private final @NotNull Class<Type> entityClass;

    /** What the subclass makes of the entity, applied before it enters the world and on every rebuild. */
    private final @NotNull Consumer<? super Type> dress;

    private @NotNull Type entity;

    private boolean destroyed;

    public EntityNPCImp(
            @NotNull EntityType entityType,
            @NotNull Location location,
            @NotNull HomelandSecurity plugin
    ){
        this(location, plugin, captureEntityClass(entityType), _ -> {});
    }

    protected EntityNPCImp(
            @NotNull Location location,
            @NotNull HomelandSecurity plugin,
            @NotNull Class<Type> entityClass,
            @NotNull Consumer<? super Type> dress
    ) {
        super(plugin, location);
        this.entityClass = entityClass;
        this.dress = dress;
        this.entity = spawnEntity();

        plugin.getNPCManager().addNPC(this);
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
                    HomelandSecurityNamespacedKey.ENTITY_NPC.getKey(),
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

        plugin.getNPCManager().removeNPC(this);
        entity = spawnEntity();
        plugin.getNPCManager().addNPC(this);

        for (UUID viewer : viewers) {
            Player player = plugin.getServer().getPlayer(viewer);
            if (player != null) {
                player.showEntity(plugin, entity);
            }
        }
        return true;
    }

    @Override
    public @NotNull Type getEntity() {
        return entity;
    }


    @Override
    public @NotNull UUID getUniqueIdentifier() {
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
        plugin.getNPCManager().removeNPC(this);
    }

    @Contract(pure = true)
    @SuppressWarnings("unchecked")
    private static <T extends Entity> Class<T> captureEntityClass(@NotNull EntityType entityType) {
        return (Class<T>) entityType.getEntityClass();
    }
}
