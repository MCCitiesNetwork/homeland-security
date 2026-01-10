package net.democracycraft.homelandSecurity.internal.util.database.entity.tables;

import net.democracycraft.homelandSecurity.internal.util.database.annotations.*;
import net.democracycraft.homelandSecurity.internal.util.database.dao.Dao;
import net.democracycraft.homelandSecurity.internal.util.database.entity.fragments.InvestigationKeyDao;
import net.democracycraft.homelandSecurity.internal.util.database.entity.fragments.OwnedClueDao;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.implementation.ItemClueDaoImp;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * Leaf DAO for item-based clues.
 * <p>
 * This is a concrete table so it can enforce an FK to investigations with SQL-level cascading.
 */
@Table(value = "item_clues", implementation = ItemClueDaoImp.class)
public interface ItemClueDao extends OwnedClueDao, InvestigationKeyDao {

    @PrimaryKey
    @Column(name = "uuid", type = SqlType.VARCHAR, length = 36, nullable = false)
    UUID getUniqueIdentifier();

    @Override
    @Column(name = "investigation_uuid", type = SqlType.VARCHAR, length = 36, nullable = false)
    @ForeignKey(
            referencesDao = InvestigationsTableDao.class,
            referencesColumn = "uuid",
            onDelete = OnDelete.CASCADE,
            onUpdate = OnUpdate.CASCADE
    )
    @Index
    UUID getInvestigationUniqueIdentifier();

    @Column(name = "item_bytes", type = SqlType.LONGBLOB, nullable = false)
    byte @NotNull [] getItemBytes();
}
