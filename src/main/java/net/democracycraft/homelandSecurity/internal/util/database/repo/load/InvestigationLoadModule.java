package net.democracycraft.homelandSecurity.internal.util.database.repo.load;

import net.democracycraft.democracyLib.api.service.engine.DemocracyService;
import net.democracycraft.homelandSecurity.internal.util.database.DatabaseRegistry;

import java.sql.Connection;
import java.util.Collection;
import java.util.UUID;

/**
 * A single, composable unit of investigation loading.
 */
public interface InvestigationLoadModule extends DemocracyService {

    /**
     * Loads data for the given investigations and stores it in the context.
     */
    void prefetch(Connection connection, DatabaseRegistry database, Collection<UUID> investigationUuids, InvestigationLoadContext context);
}
