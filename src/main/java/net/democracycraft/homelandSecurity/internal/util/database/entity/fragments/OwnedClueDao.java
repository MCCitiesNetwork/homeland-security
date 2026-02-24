package net.democracycraft.homelandSecurity.internal.util.database.entity.fragments;

import net.democracycraft.democracyLib.api.database.annotations.Column;
import net.democracycraft.democracyLib.api.database.annotations.Index;
import net.democracycraft.democracyLib.api.database.annotations.SqlType;

import java.util.UUID;

/**
 * DAO fragment for clues that have an owning entity.
 * <p>
 * Not a table; inherit from a concrete DAO.
 */
public interface OwnedClueDao extends ClueDao {

    @Override
    @Column(name = "owner_uuid", type = SqlType.VARCHAR, length = 36, nullable = false)
    @Index
    UUID getOwnerUniqueIdentifier();
}
