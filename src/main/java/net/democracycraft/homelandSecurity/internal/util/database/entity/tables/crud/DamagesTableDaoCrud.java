package net.democracycraft.homelandSecurity.internal.util.database.entity.tables.crud;

import net.democracycraft.homelandSecurity.internal.util.database.MySQLManager;
import net.democracycraft.homelandSecurity.internal.util.database.dao.DaoCrud;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.DamagesTableDao;

/** CRUD wrapper for {@link DamagesTableDao}. */
public final class DamagesTableDaoCrud extends DaoCrud<DamagesTableDao> {
    public DamagesTableDaoCrud(MySQLManager mysql) {
        super(mysql, DamagesTableDao.class);
    }
}

