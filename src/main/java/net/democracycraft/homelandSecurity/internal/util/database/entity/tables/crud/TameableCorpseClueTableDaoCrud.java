package net.democracycraft.homelandSecurity.internal.util.database.entity.tables.crud;

import net.democracycraft.homelandSecurity.internal.util.database.MySQLManager;
import net.democracycraft.homelandSecurity.internal.util.database.dao.DaoCrud;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.TameableCorpseClueTableDao;

/** CRUD wrapper for {@link TameableCorpseClueTableDao} using {@link DaoCrud}. */
public final class TameableCorpseClueTableDaoCrud extends DaoCrud<TameableCorpseClueTableDao> {

    public TameableCorpseClueTableDaoCrud(MySQLManager mysql) {
        super(mysql, TameableCorpseClueTableDao.class);
    }
}

