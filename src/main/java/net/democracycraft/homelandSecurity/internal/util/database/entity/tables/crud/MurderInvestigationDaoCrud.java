package net.democracycraft.homelandSecurity.internal.util.database.entity.tables.crud;

import net.democracycraft.homelandSecurity.internal.util.database.MySQLManager;
import net.democracycraft.homelandSecurity.internal.util.database.dao.DaoCrud;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.MurderInvestigationDao;

/** CRUD wrapper for {@link MurderInvestigationDao} using {@link DaoCrud}. */
public final class MurderInvestigationDaoCrud extends DaoCrud<MurderInvestigationDao> {

    public MurderInvestigationDaoCrud(MySQLManager mysql) {
        super(mysql, MurderInvestigationDao.class);
    }
}


