package net.democracycraft.homelandSecurity.internal.util.database.entity.tables.crud;

import net.democracycraft.homelandSecurity.internal.util.database.MySQLManager;
import net.democracycraft.homelandSecurity.internal.util.database.dao.DaoCrud;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.InvestigationsTableDao;

/** CRUD wrapper for {@link InvestigationsTableDao} using {@link DaoCrud}. */
public final class InvestigationsTableDaoCrud extends DaoCrud<InvestigationsTableDao> {

    public InvestigationsTableDaoCrud(MySQLManager mysql) {
        super(mysql, InvestigationsTableDao.class);
    }
}

