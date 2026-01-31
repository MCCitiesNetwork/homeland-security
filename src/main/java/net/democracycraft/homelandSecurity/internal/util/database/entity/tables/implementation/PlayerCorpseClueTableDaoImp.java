package net.democracycraft.homelandSecurity.internal.util.database.entity.tables.implementation;

import net.democracycraft.homelandSecurity.internal.util.database.annotations.PersistenceConstructor;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.PlayerCorpseClueTableDao;

import java.util.Objects;
import java.util.UUID;

/** Simple immutable implementation of {@link PlayerCorpseClueTableDao}. */
public final class PlayerCorpseClueTableDaoImp implements PlayerCorpseClueTableDao {

    private final UUID investigationUuid;

    private final String clueType;

    // Keyed describable
    private final String key;
    private final String namespace;
    private final String name;
    private final String description;

    // Location
    private final UUID worldUniqueIdentifier;
    private final Double x;
    private final Double y;
    private final Double z;
    private final Float yaw;
    private final Float pitch;

    // Optional owner uuid from ClueDao
    private final UUID ownerUuid;

    // Corpse
    private final UUID corpseUuid;
    private final long timeOfDeathEpochMs;

    @PersistenceConstructor({
            "investigation_uuid",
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
            "owner_uuid",
            "uuid",
            "time_of_death_epoch_ms"
    })
    public PlayerCorpseClueTableDaoImp(
            UUID investigationUuid,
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
            UUID ownerUuid,
            UUID corpseUuid,
            long timeOfDeathEpochMs
    ) {
        this.investigationUuid = Objects.requireNonNull(investigationUuid, "investigationUuid");
        this.clueType = Objects.requireNonNull(clueType, "clueType");
        this.key = key;
        this.namespace = namespace;
        this.name = name;
        this.description = description;
        this.worldUniqueIdentifier = Objects.requireNonNull(worldUniqueIdentifier, "worldUniqueIdentifier");
        this.x = x;
        this.y = y;
        this.z = z;
        this.yaw = yaw;
        this.pitch = pitch;
        this.ownerUuid = ownerUuid;
        this.corpseUuid = Objects.requireNonNull(corpseUuid, "corpseUuid");
        this.timeOfDeathEpochMs = timeOfDeathEpochMs;
    }

    @Override
    public UUID getInvestigationUniqueIdentifier() {
        return investigationUuid;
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

    @Override
    public UUID getOwnerUniqueIdentifier() {
        return ownerUuid;
    }

    @Override
    public UUID getUniqueIdentifier() {
        return corpseUuid;
    }

    @Override
    public long getTimeOfDeathEpochMs() {
        return timeOfDeathEpochMs;
    }
}
