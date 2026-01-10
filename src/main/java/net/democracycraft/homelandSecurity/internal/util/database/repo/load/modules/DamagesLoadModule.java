package net.democracycraft.homelandSecurity.internal.util.database.repo.load.modules;

import net.democracycraft.homelandSecurity.internal.util.database.DatabaseRegistry;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.DamagesTableDao;
import net.democracycraft.homelandSecurity.internal.util.database.repo.load.ContextKey;
import net.democracycraft.homelandSecurity.internal.util.database.repo.load.InvestigationLoadContext;
import net.democracycraft.homelandSecurity.internal.util.database.repo.load.InvestigationLoadModule;
import net.democracycraft.homelandSecurity.internal.util.database.repo.load.TypeRef;
import org.jetbrains.annotations.NotNull;

import java.sql.Connection;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Loads damages for investigations.
 */
public final class DamagesLoadModule implements InvestigationLoadModule {

    public static final ContextKey<Map<UUID, List<DamagesTableDao>>> DAMAGES_BY_INVESTIGATION_UUID =
            new ContextKey<>(new TypeRef<>() {});

    @Override
    public @NotNull String getServiceName() {
        return "damages";
    }

    @Override
    public void prefetch(Connection connection,
                         DatabaseRegistry database,
                         Collection<UUID> investigationUuids,
                         InvestigationLoadContext context) {
        List<DamagesTableDao> damages = database.damages().selectIn(connection, "investigation_uuid", List.copyOf(investigationUuids));

        Map<UUID, List<DamagesTableDao>> byInv = new HashMap<>();
        for (DamagesTableDao row : damages) {
            byInv.computeIfAbsent(row.getInvestigationUniqueIdentifier(), k -> new ArrayList<>()).add(row);
        }

        context.put(DAMAGES_BY_INVESTIGATION_UUID, byInv);
    }
}
