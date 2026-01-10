package net.democracycraft.homelandSecurity.internal.util.database.entity.tables.implementation;

import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.MurderInvestigationDao;

import java.util.Objects;
import java.util.UUID;

/** Simple immutable implementation of {@link MurderInvestigationDao}. */
public final class MurderInvestigationDaoImp implements MurderInvestigationDao {

    private final UUID investigationUuid;
    private final boolean selfDefence;
    private final UUID corpseClueInvestigationUuid;
    private final String deathCause;

    public MurderInvestigationDaoImp(UUID investigationUuid, boolean selfDefence, UUID corpseClueInvestigationUuid, String deathCause) {
        this.investigationUuid = Objects.requireNonNull(investigationUuid, "investigationUuid");
        this.selfDefence = selfDefence;
        this.corpseClueInvestigationUuid = corpseClueInvestigationUuid;
        this.deathCause = Objects.requireNonNull(deathCause, "deathCause");
    }

    @Override
    public UUID getInvestigationUniqueIdentifier() {
        return investigationUuid;
    }

    @Override
    public boolean isSelfDefence() {
        return selfDefence;
    }

    @Override
    public UUID getCorpseClueInvestigationUniqueIdentifier() {
        return corpseClueInvestigationUuid;
    }

    @Override
    public String getDeathCause() {
        return deathCause;
    }
}
