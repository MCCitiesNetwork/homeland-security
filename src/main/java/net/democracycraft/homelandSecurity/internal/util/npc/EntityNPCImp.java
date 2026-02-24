package net.democracycraft.homelandSecurity.internal.util.npc;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.util.npc.EntityNPC;
import org.bukkit.Location;
import org.bukkit.entity.*;
import org.jetbrains.annotations.NotNull;
import org.jspecify.annotations.NonNull;

import java.util.UUID;

public class EntityNPCImp extends NPCImp implements EntityNPC {

    private final Entity entity;

    public EntityNPCImp(
            @NotNull EntityType entityType,
            @NotNull Location location,
            @NotNull HomelandSecurity plugin
    ) {
        super(plugin, location);
        this.entity = location.getWorld().spawnEntity(location, entityType);

        entity.setVisibleByDefault(false);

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
    public @NonNull Entity getEntity() {
        return entity;
    }

    @Override
    public @NonNull UUID getUniqueIdentifier() {
        return entity.getUniqueId();
    }

    @Override
    public void spawn(@NotNull Player player) {
        viewers.add(player.getUniqueId());
        player.showEntity(plugin, entity);
    }

    @Override
    public void despawn(@NotNull Player player) {
        viewers.remove(player.getUniqueId());
        player.hideEntity(plugin, entity);
    }

    @Override
    public void destroy() {
        viewers.clear();
        entity.remove();
    }

}

