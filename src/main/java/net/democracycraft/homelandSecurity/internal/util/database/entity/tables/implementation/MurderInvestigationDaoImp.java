package net.democracycraft.homelandSecurity.internal.util.database.entity.tables.implementation;

import net.democracycraft.homelandSecurity.internal.util.database.annotations.PersistenceConstructor;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.MurderInvestigationDao;

import java.util.Objects;
import java.util.UUID;

/** Simple immutable implementation of {@link MurderInvestigationDao}. */
public final class MurderInvestigationDaoImp implements MurderInvestigationDao {

    private final UUID investigationUuid;
    private final boolean selfDefence;
    private final UUID corpseClueInvestigationUuid;
    private final String deathCause;

    @PersistenceConstructor({"corpse_clue_investigation_uuid", "death_cause", "investigation_uuid", "self_defence"})
    public MurderInvestigationDaoImp(UUID corpseClueInvestigationUuid, String deathCause, UUID investigationUuid, boolean selfDefence) {
        this.corpseClueInvestigationUuid = corpseClueInvestigationUuid;
        this.deathCause = Objects.requireNonNull(deathCause, "deathCause");
        this.investigationUuid = Objects.requireNonNull(investigationUuid, "investigationUuid");
        this.selfDefence = selfDefence;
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
