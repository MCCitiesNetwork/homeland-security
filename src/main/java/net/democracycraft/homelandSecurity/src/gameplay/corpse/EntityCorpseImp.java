package net.democracycraft.homelandSecurity.src.gameplay.corpse;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.data.TimestampDto;
import net.democracycraft.homelandSecurity.api.data.corpse.EntityCorpseDto;
import net.democracycraft.homelandSecurity.api.gameplay.corpse.EntityCorpse;
import net.democracycraft.homelandSecurity.api.util.KeyedDescribable;
import net.democracycraft.homelandSecurity.src.util.DescribableImp;
import net.democracycraft.homelandSecurity.src.util.KeyedDescribableImp;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

public abstract class EntityCorpseImp<EntityCorpseDataType extends EntityCorpseDto> extends CorpseImp<EntityCorpseDataType> implements EntityCorpse<EntityCorpseDataType>  {

    private final EntityType entityType;
    private final UUID entityUniqueIdentifier;
    private final KeyedDescribable keyedDescribable;

    public EntityCorpseImp(EntityType entityType, UUID entityUniqueIdentifier, UUID corpseUniqueIdentifier, TimestampDto timeOfDeath, Location location) {
        super(corpseUniqueIdentifier, timeOfDeath, location);
        this.entityType = entityType;
        this.entityUniqueIdentifier = entityUniqueIdentifier;
        keyedDescribable = defineKeyedDescribable(Component.text(entityType.name()));
    }

    public EntityCorpseImp(EntityType entityType, UUID entityUniqueIdentifier, Location corpseLocation) {
        super(corpseLocation);
        this.entityType = entityType;
        this.entityUniqueIdentifier = entityUniqueIdentifier;
        keyedDescribable = defineKeyedDescribable(Component.text(entityType.name()));
    }

    public EntityCorpseImp(Entity entity){
        super(entity.getLocation());
        this.entityType = entity.getType();
        this.entityUniqueIdentifier = entity.getUniqueId();
        keyedDescribable = defineKeyedDescribable(entity.name());
    }

    @Override
    public EntityType getEntityType() {
        return entityType;
    }

    @Override
    public UUID getEntityUniqueIdentifier() {
        return entityUniqueIdentifier;
    }

    public @NotNull KeyedDescribable defineKeyedDescribable(Component entityName) {
        final KeyedDescribable keyedDescribable;
        HomelandSecurity homelandSecurity = HomelandSecurity.getInstance();
        NamespacedKey namespacedKey;
        if(homelandSecurity == null) {
            namespacedKey = new NamespacedKey("HomelandSecurity", "corpse_" + entityName);
        }else{
            namespacedKey = new NamespacedKey(HomelandSecurity.getInstance(), "corpse_" + entityName);
        }

        keyedDescribable = new KeyedDescribableImp(namespacedKey, new DescribableImp(entityName, entityName.append(Component.text(" Corpse"))));
        return keyedDescribable;
    }

    @Override
    public KeyedDescribable getKeyedDescribable() {
        return keyedDescribable;
    }
}
