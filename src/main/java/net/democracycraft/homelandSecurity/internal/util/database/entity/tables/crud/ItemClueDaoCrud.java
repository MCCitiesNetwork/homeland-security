package net.democracycraft.homelandSecurity.internal.util.database.entity.tables.crud;

import net.democracycraft.homelandSecurity.internal.util.database.MySQLManager;
import net.democracycraft.homelandSecurity.internal.util.database.dao.DaoCrud;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.ItemClueDao;

/** CRUD wrapper for {@link ItemClueDao} using {@link DaoCrud}. */
public final class ItemClueDaoCrud extends DaoCrud<ItemClueDao> {

    public ItemClueDaoCrud(MySQLManager mysql) {
        super(mysql, ItemClueDao.class);
    }
}
