package net.democracycraft.homelandSecurity.internal.util.database.entity.tables.crud;

import net.democracycraft.homelandSecurity.internal.util.database.MySQLManager;
import net.democracycraft.homelandSecurity.internal.util.database.dao.DaoCrud;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.FightsTableDao;

/** CRUD wrapper for {@link FightsTableDao}. */
public final class FightsTableDaoCrud extends DaoCrud<FightsTableDao> {
    public FightsTableDaoCrud(MySQLManager mysql) {
        super(mysql, FightsTableDao.class);
    }
}

