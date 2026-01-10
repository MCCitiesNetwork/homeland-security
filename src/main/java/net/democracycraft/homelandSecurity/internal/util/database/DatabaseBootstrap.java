package net.democracycraft.homelandSecurity.internal.util.database;

import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.*;
import net.democracycraft.homelandSecurity.internal.util.database.table.DaoAutoTable;

/**
 * Creates database tables required for persistence (in FK-safe order).
 */
public final class DatabaseBootstrap {

    private DatabaseBootstrap() {
    }

    public static void createTables(MySQLManager mysql) {
        // Parent tables first
        new DaoAutoTable(mysql, InvestigationsTableDao.class).createTable();
        new DaoAutoTable(mysql, MurderInvestigationDao.class).createTable();

        // Fight / damage tables (linked to investigations)
        new DaoAutoTable(mysql, FightsTableDao.class).createTable();
        new DaoAutoTable(mysql, DamagesTableDao.class).createTable();

        new DaoAutoTable(mysql, ItemClueDao.class).createTable();
        new DaoAutoTable(mysql, PlayerCorpseClueTableDao.class).createTable();
        new DaoAutoTable(mysql, TameableCorpseClueTableDao.class).createTable();
    }
}
