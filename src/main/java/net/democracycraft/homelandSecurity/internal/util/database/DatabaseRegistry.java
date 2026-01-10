package net.democracycraft.homelandSecurity.internal.util.database;

import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.crud.DamagesTableDaoCrud;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.crud.FightsTableDaoCrud;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.crud.InvestigationsTableDaoCrud;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.crud.ItemClueDaoCrud;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.crud.MurderInvestigationDaoCrud;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.crud.PlayerCorpseClueTableDaoCrud;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.crud.TameableCorpseClueTableDaoCrud;
import net.democracycraft.homelandSecurity.internal.util.database.table.DaoAutoTable;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Central holder for database singletons.
 * <p>
 * Notes:
 * - {@link DaoAutoTable} instances are schema helpers (createTable/metadata) and are NOT used for queries.
 * - Query execution must go through the centralized *DaoCrud singletons exposed here.
 */
public final class DatabaseRegistry {

    private final MySQLManager mysql;

    // optional schema table helpers (inspection/debugging)
    private final Map<Class<?>, DaoAutoTable> schemaTables;

    // CRUD singletons (mandatory)
    private final InvestigationsTableDaoCrud investigations;
    private final MurderInvestigationDaoCrud murderInvestigations;
    private final FightsTableDaoCrud fights;
    private final DamagesTableDaoCrud damages;
    private final ItemClueDaoCrud itemClues;
    private final PlayerCorpseClueTableDaoCrud playerCorpseClues;
    private final TameableCorpseClueTableDaoCrud tameableCorpseClues;

    DatabaseRegistry(MySQLManager mysql, Map<Class<?>, DaoAutoTable> schemaTables) {
        this.mysql = Objects.requireNonNull(mysql, "mysql");
        this.schemaTables = Collections.unmodifiableMap(new LinkedHashMap<>(Objects.requireNonNull(schemaTables, "schemaTables")));

        this.investigations = new InvestigationsTableDaoCrud(mysql);
        this.murderInvestigations = new MurderInvestigationDaoCrud(mysql);
        this.fights = new FightsTableDaoCrud(mysql);
        this.damages = new DamagesTableDaoCrud(mysql);
        this.itemClues = new ItemClueDaoCrud(mysql);
        this.playerCorpseClues = new PlayerCorpseClueTableDaoCrud(mysql);
        this.tameableCorpseClues = new TameableCorpseClueTableDaoCrud(mysql);
    }

    public static SchemaTablesBuilder schemaTablesBuilder() {
        return new SchemaTablesBuilder();
    }

    public MySQLManager mysql() {
        return mysql;
    }

    public Map<Class<?>, DaoAutoTable> schemaTables() {
        return schemaTables;
    }

    public InvestigationsTableDaoCrud investigations() {
        return investigations;
    }

    public MurderInvestigationDaoCrud murderInvestigations() {
        return murderInvestigations;
    }

    public FightsTableDaoCrud fights() {
        return fights;
    }

    public DamagesTableDaoCrud damages() {
        return damages;
    }

    public ItemClueDaoCrud itemClues() {
        return itemClues;
    }

    public PlayerCorpseClueTableDaoCrud playerCorpseClues() {
        return playerCorpseClues;
    }

    public TameableCorpseClueTableDaoCrud tameableCorpseClues() {
        return tameableCorpseClues;
    }

    /** Builder for the optional schema table map, keyed by DAO class. */
    public static final class SchemaTablesBuilder {
        private final Map<Class<?>, DaoAutoTable> out = new LinkedHashMap<>();

        public SchemaTablesBuilder register(Class<?> daoClass, DaoAutoTable table) {
            out.put(Objects.requireNonNull(daoClass, "daoClass"), Objects.requireNonNull(table, "table"));
            return this;
        }

        public Map<Class<?>, DaoAutoTable> build() {
            return out;
        }
    }
}

