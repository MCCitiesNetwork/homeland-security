package net.democracycraft.homelandSecurity.internal.util.database.entity.fragments;

import net.democracycraft.homelandSecurity.internal.util.database.annotations.Column;
import net.democracycraft.homelandSecurity.internal.util.database.annotations.SqlType;

import java.util.UUID;

/**
 * DAO fragment for entities that belong to an investigation.
 * <p>
 * Not a table; intended to be inherited by final DAOs that need an investigation FK.
 */
public interface InvestigationKeyDao {

    @Column(name = "investigation_uuid", type = SqlType.VARCHAR, length = 36, nullable = false)
    UUID getInvestigationUniqueIdentifier();
}
