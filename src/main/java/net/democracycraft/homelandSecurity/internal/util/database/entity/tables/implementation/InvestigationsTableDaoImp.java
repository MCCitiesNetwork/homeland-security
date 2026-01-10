package net.democracycraft.homelandSecurity.internal.util.database.entity.tables.implementation;

import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.InvestigationsTableDao;

import java.util.Objects;
import java.util.UUID;

/** Simple immutable implementation of {@link InvestigationsTableDao}. */
public final class InvestigationsTableDaoImp implements InvestigationsTableDao {

    private final UUID uuid;
    private final String investigationType;

    // InvestigationDao fragment columns
    private final String titlePlainText;
    private final String status;
    private final long createdAtEpochMs;

    public InvestigationsTableDaoImp(UUID uuid, String investigationType, String titlePlainText, String status, long createdAtEpochMs) {
        this.uuid = Objects.requireNonNull(uuid, "uuid");
        this.investigationType = Objects.requireNonNull(investigationType, "investigationType");
        this.titlePlainText = titlePlainText;
        this.status = status;
        this.createdAtEpochMs = createdAtEpochMs;
    }

    @Override
    public UUID getUniqueIdentifier() {
        return uuid;
    }

    @Override
    public String getInvestigationType() {
        return investigationType;
    }

    @Override
    public String getTitlePlainText() {
        return titlePlainText;
    }

    @Override
    public String getStatus() {
        return status;
    }

    @Override
    public long getCreatedAtEpochMs() {
        return createdAtEpochMs;
    }
}