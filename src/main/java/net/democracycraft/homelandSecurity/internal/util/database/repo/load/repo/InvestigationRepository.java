package net.democracycraft.homelandSecurity.internal.util.database.repo.load.repo;

import net.democracycraft.homelandSecurity.api.data.investigation.InvestigationDto;
import net.democracycraft.homelandSecurity.internal.util.database.MySQLManager;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.crud.InvestigationsTableDaoCrud;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.implementation.InvestigationsTableDaoImp;

import java.sql.Connection;

/**
 * Persistence operations for the base {@code investigations} table.
 */
public final class InvestigationRepository {

    private final MySQLManager mysql;
    private final InvestigationsTableDaoCrud dao;

    public InvestigationRepository(MySQLManager mysql) {
        this.mysql = mysql;
        this.dao = new InvestigationsTableDaoCrud(mysql);
    }

    public void upsertBase(InvestigationDto dto, String investigationType) {
        upsertBase(mysql.getConnection(), dto, investigationType);
    }

    public void upsertBase(Connection conn, InvestigationDto dto, String investigationType) {
        dao.upsert(conn, new InvestigationsTableDaoImp(
               dto.createdAt().toEpochMilliUtc(),
                investigationType,
                dto.status(),
                dto.titlePlainText(),
                dto.uniqueIdentifier()
        ));
    }

}
