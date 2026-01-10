package net.democracycraft.homelandSecurity.internal.util.database.entity.tables;

import net.democracycraft.homelandSecurity.internal.util.database.annotations.Column;
import net.democracycraft.homelandSecurity.internal.util.database.annotations.Index;
import net.democracycraft.homelandSecurity.internal.util.database.annotations.PrimaryKey;
import net.democracycraft.homelandSecurity.internal.util.database.annotations.SqlType;
import net.democracycraft.homelandSecurity.internal.util.database.annotations.Table;
import net.democracycraft.homelandSecurity.internal.util.database.dao.Dao;
import net.democracycraft.homelandSecurity.internal.util.database.entity.fragments.InvestigationDao;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.implementation.InvestigationsTableDaoImp;

import java.util.UUID;

/**
 * Base table for all investigations.
 * <p>
 * This table enables a single foreign key target for all clue types.
 * Investigation-specific fields should live in subtype tables (e.g. {@code murder_investigations}).
 */
@Table(value = "investigations", implementation = InvestigationsTableDaoImp.class)
public interface InvestigationsTableDao extends InvestigationDao {

    @PrimaryKey
    @Column(name = "uuid", type = SqlType.VARCHAR, length = 36, nullable = false)
    UUID getUniqueIdentifier();

    /** Helpful for querying/filtering. */
    @Override
    @Column(name = "investigation_type", type = SqlType.VARCHAR, length = 64, nullable = false)
    @Index
    String getInvestigationType();
}
