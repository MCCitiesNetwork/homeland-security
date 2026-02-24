package net.democracycraft.homelandSecurity.internal.util.database.entity.tables;

import net.democracycraft.democracyLib.api.database.annotations.Column;
import net.democracycraft.democracyLib.api.database.annotations.SqlType;
import net.democracycraft.democracyLib.api.database.annotations.Table;
import net.democracycraft.homelandSecurity.internal.util.database.entity.fragments.OwnedClueDao;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * Leaf DAO for item-based clues.
 * <p>
 * This is a concrete table so it can enforce an FK to investigations with SQL-level cascading.
 */
@Table("item_clues")
public interface ItemClueDao extends OwnedClueDao {

    @Column(name = "item_bytes", type = SqlType.BLOB, nullable = false)
    byte[] getItemBytes();
}
