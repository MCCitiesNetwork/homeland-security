package net.democracycraft.homelandSecurity.internal.util.database.repo.load.modules;

import net.democracycraft.homelandSecurity.internal.util.database.DatabaseRegistry;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.MurderInvestigationDao;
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
 * Loads murder-specific subtype rows from {@code murder_investigations}.
 */
public final class MurderSubtypeLoadModule implements InvestigationLoadModule {

    public static final ContextKey<Map<UUID, MurderInvestigationDao>> MURDER_BY_INVESTIGATION_UUID =
            new ContextKey<>(new TypeRef<>() {});

    @Override
    public @NotNull String getServiceName() {
        return "murder-subtype";
    }

    @Override
    public void prefetch(Connection connection,
                         DatabaseRegistry database,
                         Collection<UUID> investigationUuids,
                         InvestigationLoadContext context) {
        List<MurderInvestigationDao> rows = database.murderInvestigations().selectIn(connection, "investigation_uuid", List.copyOf(investigationUuids));

        Map<UUID, MurderInvestigationDao> byInv = new HashMap<>();
        for (MurderInvestigationDao row : rows) {
            byInv.put(row.getInvestigationUniqueIdentifier(), row);
        }

        context.put(MURDER_BY_INVESTIGATION_UUID, byInv);
    }
}
