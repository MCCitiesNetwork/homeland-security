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

public class EntityNPCImp<Type extends Entity> extends NPCImp implements EntityNPC<Type> {

    private final Type entity;

    public EntityNPCImp(
            @NotNull EntityType entityType,
            @NotNull Location location,
            @NotNull HomelandSecurity plugin
    ){
        this(location, plugin, captureEntityClass(entityType));
    }

    public EntityNPCImp(
            @NotNull Location location,
            @NotNull HomelandSecurity plugin,
            @NotNull Class<Type> entityClass
    ) {
        super(plugin, location);

        this.entity = location.getWorld().spawn(location, entityClass);

        entity.setVisibleByDefault(false);

        entity.getPersistentDataContainer().set(
                HomelandSecurityNamespacedKey.ENTITY_NPC.getKey(),
                PersistentDataType.BOOLEAN,
                true
        );

        if (entity instanceof LivingEntity livingEntity) {
            livingEntity.setAI(false);
            livingEntity.setCollidable(false);
            livingEntity.setGravity(false);
            livingEntity.setInvulnerable(true);
            livingEntity.setSilent(true);

            if (livingEntity instanceof Tameable) {
                if (entity instanceof Cat cat) {
                    cat.setLyingDown(true);
                }
            }
        }


        plugin.getNPCManager().addNPC(this);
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
        if (plugin.isEnabled()) {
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

    @Override
    public void destroy() {
        viewers.clear();
        entity.remove();
    }

    @Contract(pure = true)
    @SuppressWarnings("unchecked")
    private static <T extends Entity> Class<T> captureEntityClass(@NotNull EntityType entityType) {
        return (Class<T>) entityType.getEntityClass();
    }
}

