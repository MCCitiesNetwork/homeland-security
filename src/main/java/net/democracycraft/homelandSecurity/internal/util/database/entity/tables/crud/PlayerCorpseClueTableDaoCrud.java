package net.democracycraft.homelandSecurity.internal.util.database.entity.tables.crud;

import net.democracycraft.homelandSecurity.internal.util.database.MySQLManager;
import net.democracycraft.homelandSecurity.internal.util.database.dao.DaoCrud;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.PlayerCorpseClueTableDao;

/** CRUD wrapper for {@link PlayerCorpseClueTableDao} using {@link DaoCrud}. */
public final class PlayerCorpseClueTableDaoCrud extends DaoCrud<PlayerCorpseClueTableDao> {

    public PlayerCorpseClueTableDaoCrud(MySQLManager mysql) {
        super(mysql, PlayerCorpseClueTableDao.class);
    }
}

