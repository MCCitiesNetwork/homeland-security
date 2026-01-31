package net.democracycraft.homelandSecurity.internal.util.database.entity.tables.implementation;

import net.democracycraft.homelandSecurity.internal.util.database.annotations.PersistenceConstructor;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.ItemClueDao;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;
import java.util.UUID;

/** Simple immutable implementation of {@link ItemClueDao}. */
public final class ItemClueDaoImp implements ItemClueDao {

    private final UUID uuid;
    private final UUID investigationUuid;

    // From ClueDao / KeyedDescribableDao / LocationDao / OwnedClueDao fragments
    private final String clueType;

    private final String key;
    private final String namespace;
    private final String name;
    private final String description;

    private final UUID worldUniqueIdentifier;
    private final Double x;
    private final Double y;
    private final Double z;
    private final Float yaw;
    private final Float pitch;

    private final UUID ownerUuid;

    private final byte @NotNull [] itemBytes;

    @PersistenceConstructor({
            "uuid",
            "investigation_uuid",
            "owner_uuid",
            "clue_type",
            "key",
            "namespace",
            "name",
            "description",
            "world_uuid",
            "x",
            "y",
            "z",
            "yaw",
            "pitch",
            "item_bytes"
    })
    public ItemClueDaoImp(
            UUID uuid,
            UUID investigationUuid,
            UUID ownerUuid,
            String clueType,
            String key,
            String namespace,
            String name,
            String description,
            UUID worldUniqueIdentifier,
            Double x,
            Double y,
            Double z,
            Float yaw,
            Float pitch,
            byte @NotNull [] itemBytes
    ) {
        this.uuid = Objects.requireNonNull(uuid, "uuid");
        this.investigationUuid = Objects.requireNonNull(investigationUuid, "investigationUuid");
        this.ownerUuid = ownerUuid;
        this.clueType = clueType;

        this.key = key;
        this.namespace = namespace;
        this.name = name;
        this.description = description;

        this.worldUniqueIdentifier = worldUniqueIdentifier;
        this.x = x;
        this.y = y;
        this.z = z;
        this.yaw = yaw;
        this.pitch = pitch;

        this.itemBytes = Objects.requireNonNull(itemBytes, "itemBytes");
    }

    @Override
    public UUID getUniqueIdentifier() {
        return uuid;
    }

    @Override
    public UUID getInvestigationUniqueIdentifier() {
        return investigationUuid;
    }

    @Override
    public byte @NotNull [] getItemBytes() {
        return itemBytes;
    }

    @Override
    public UUID getOwnerUniqueIdentifier() {
        return ownerUuid;
    }

    @Override
    public String getClueType() {
        return clueType;
    }

    @Override
    public String getKey() {
        return key;
    }

    @Override
    public String getNamespace() {
        return namespace;
    }

    @Override
    public String getName() {
        return name;
    }

    @Override
    public String getDescription() {
        return description;
    }

    @Override
    public UUID getWorldUniqueIdentifier() {
        return worldUniqueIdentifier;
    }

    @Override
    public Double getX() {
        return x;
    }

    @Override
    public Double getY() {
        return y;
    }

    @Override
    public Double getZ() {
        return z;
    }

    @Override
    public Float getYaw() {
        return yaw;
    }

    @Override
    public Float getPitch() {
        return pitch;
    }
}
