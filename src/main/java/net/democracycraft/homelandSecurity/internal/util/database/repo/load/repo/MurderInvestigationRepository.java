package net.democracycraft.homelandSecurity.internal.util.database.repo.load.repo;

import java.sql.Connection;
import java.util.UUID;

import net.democracycraft.homelandSecurity.api.data.investigation.MurderInvestigationDto;
import net.democracycraft.homelandSecurity.internal.util.database.MySQLManager;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.crud.MurderInvestigationDaoCrud;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.implementation.MurderInvestigationDaoImp;
import net.democracycraft.homelandSecurity.internal.util.database.repo.InvestigationType;

/**
 * Persistence operations for {@code murder_investigations}.
 */
public final class MurderInvestigationRepository {

    private static final InvestigationType TYPE = InvestigationType.MURDER;

    private final MySQLManager mysql;
    private final InvestigationRepository baseRepo;
    private final MurderInvestigationDaoCrud dao;

    public MurderInvestigationRepository(MySQLManager mysql, MurderInvestigationDaoCrud dao) {
        this.mysql = mysql;
        this.baseRepo = new InvestigationRepository(mysql);
        this.dao = dao;
    }

    public void upsert(MurderInvestigationDto dto, UUID ignoredLegacyCorpseClueUuid) {
        upsert(mysql.getConnection(), dto, ignoredLegacyCorpseClueUuid);
    }

    public void upsert(Connection conn, MurderInvestigationDto dto, UUID ignoredLegacyCorpseClueUuid) {
        baseRepo.upsertBase(conn, dto, TYPE.name());
        // corpse clue row identity is the investigation UUID
        dao.upsert(conn, new MurderInvestigationDaoImp(
                dto.uniqueIdentifier(),
                dto.deathCause().name(),
                dto.uniqueIdentifier(),
                dto.selfDefence()
        ));
    }
}
