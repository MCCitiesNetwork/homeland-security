package net.democracycraft.homelandSecurity.internal.util.database.repo.load.repo;

import net.democracycraft.homelandSecurity.api.data.damage.FightDto;
import net.democracycraft.homelandSecurity.internal.util.database.MySQLManager;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.crud.FightsTableDaoCrud;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.implementation.FightsTableDaoImp;

import java.sql.Connection;
import java.util.UUID;

/** Persistence operations for {@code fights}. */
public final class FightRepository {

    private final FightsTableDaoCrud dao;

    public FightRepository(FightsTableDaoCrud dao) {
        this.dao = dao;
    }

    /** @deprecated prefer {@link #FightRepository(FightsTableDaoCrud)} (use centralized CRUD singletons). */
    @Deprecated
    public FightRepository(MySQLManager mysql) {
        this(new FightsTableDaoCrud(mysql));
    }

    public void upsert(Connection conn, UUID investigationUuid, FightDto fight) {
        dao.upsert(conn, new FightsTableDaoImp(
                investigationUuid,
                fight.getFightUniqueIdentifier(),
                fight.getFightStart().toEpochMilliUtc(),
                fight.getFightEnd().toEpochMilliUtc()
        ));
    }

}
