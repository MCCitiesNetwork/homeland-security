package net.democracycraft.homelandSecurity.internal.util.database.repo.load.modules;

import net.democracycraft.homelandSecurity.internal.util.database.DatabaseRegistry;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.FightsTableDao;
import net.democracycraft.homelandSecurity.internal.util.database.repo.load.ContextKey;
import net.democracycraft.homelandSecurity.internal.util.database.repo.load.InvestigationLoadContext;
import net.democracycraft.homelandSecurity.internal.util.database.repo.load.InvestigationLoadModule;
import net.democracycraft.homelandSecurity.internal.util.database.repo.load.TypeRef;
import org.jetbrains.annotations.NotNull;

import java.sql.Connection;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Loads fights for investigations
 */
public final class FightLoadModule implements InvestigationLoadModule {

    public static final ContextKey<Map<UUID, FightsTableDao>> FIGHTS_BY_INVESTIGATION_UUID =
            new ContextKey<>(new TypeRef<>() {});

    @Override
    public @NotNull String getServiceName() {
        return "fights";
    }

    @Override
    public void prefetch(Connection connection,
                         DatabaseRegistry database,
                         Collection<UUID> investigationUuids,
                         InvestigationLoadContext context) {
        List<FightsTableDao> fights = database.fights().selectIn(connection, "investigation_uuid", List.copyOf(investigationUuids));

        Map<UUID, FightsTableDao> byInv = new HashMap<>();
        for (FightsTableDao row : fights) {
            byInv.put(row.getInvestigationUniqueIdentifier(), row);
        }

        context.put(FIGHTS_BY_INVESTIGATION_UUID, byInv);
    }
}
