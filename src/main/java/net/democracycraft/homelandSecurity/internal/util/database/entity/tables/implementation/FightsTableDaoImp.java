package net.democracycraft.homelandSecurity.internal.util.database.entity.tables.implementation;

import net.democracycraft.homelandSecurity.internal.util.database.annotations.PersistenceConstructor;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.FightsTableDao;

import java.util.Objects;
import java.util.UUID;

/** Simple immutable implementation of {@link FightsTableDao}. */
public final class FightsTableDaoImp implements FightsTableDao {

    private final UUID investigationUuid;
    private final UUID fightUuid;
    private final long fightStartEpochMs;
    private final long fightEndEpochMs;

    @PersistenceConstructor({"investigation_uuid", "fight_uuid", "fight_start_epoch_ms", "fight_end_epoch_ms"})
    public FightsTableDaoImp(UUID investigationUuid, UUID fightUuid, long fightStartEpochMs, long fightEndEpochMs) {
        this.investigationUuid = Objects.requireNonNull(investigationUuid, "investigationUuid");
        this.fightUuid = Objects.requireNonNull(fightUuid, "fightUuid");
        this.fightStartEpochMs = fightStartEpochMs;
        this.fightEndEpochMs = fightEndEpochMs;
    }

    public FightsTableDaoImp(long fightEndEpochMs, long fightStartEpochMs, UUID fightUuid, UUID investigationUuid) {
        this.fightEndEpochMs = fightEndEpochMs;
        this.fightStartEpochMs = fightStartEpochMs;
        this.fightUuid = fightUuid;
        this.investigationUuid = investigationUuid;
    }

    @Override
    public UUID getInvestigationUniqueIdentifier() {
        return investigationUuid;
    }

    @Override
    public UUID getFightUniqueIdentifier() {
        return fightUuid;
    }

    @Override
    public long getFightStartEpochMs() {
        return fightStartEpochMs;
    }

    @Override
    public long getFightEndEpochMs() {
        return fightEndEpochMs;
    }
}
