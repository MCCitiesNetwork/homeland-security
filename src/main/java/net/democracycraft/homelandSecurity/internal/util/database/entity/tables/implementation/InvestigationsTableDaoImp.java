package net.democracycraft.homelandSecurity.internal.util.database.entity.tables.implementation;

import net.democracycraft.homelandSecurity.internal.util.database.annotations.PersistenceConstructor;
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

    @PersistenceConstructor({"created_at_epoch_ms", "investigation_type", "status", "title_plain_text", "uuid"})
    public InvestigationsTableDaoImp(long createdAtEpochMs, String investigationType, String status, String titlePlainText, UUID uuid) {
        this.createdAtEpochMs = createdAtEpochMs;
        this.investigationType = Objects.requireNonNull(investigationType, "investigationType");
        this.status = status;
        this.titlePlainText = titlePlainText;
        this.uuid = Objects.requireNonNull(uuid, "uuid");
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