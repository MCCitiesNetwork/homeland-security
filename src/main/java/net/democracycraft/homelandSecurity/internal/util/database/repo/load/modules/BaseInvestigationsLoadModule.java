package net.democracycraft.homelandSecurity.internal.util.database.repo.load.modules;

import net.democracycraft.homelandSecurity.internal.util.database.DatabaseRegistry;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.InvestigationsTableDao;
import net.democracycraft.homelandSecurity.internal.util.database.repo.load.ContextKey;
import net.democracycraft.homelandSecurity.internal.util.database.repo.load.InvestigationLoadContext;
import net.democracycraft.homelandSecurity.internal.util.database.repo.load.InvestigationLoadModule;
import net.democracycraft.homelandSecurity.internal.util.database.repo.load.TypeRef;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;

import java.sql.Connection;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Loads base investigation rows from {@code investigations} table.
 */
public final class BaseInvestigationsLoadModule implements InvestigationLoadModule {

    public static final ContextKey<List<InvestigationsTableDao>> BASE_ROWS =
            new ContextKey<>(new TypeRef<>() {
            });

    public static final ContextKey<List<UUID>> INVESTIGATION_UUIDS =
            new ContextKey<>(new TypeRef<>() {
            });

    public static final ContextKey<Map<UUID, InvestigationsTableDao>> BASE_BY_ID =
            new ContextKey<>(new TypeRef<>() {
            });

    @Contract(pure = true)
    @Override
    public @NotNull String getServiceName() {
        return "base";
    }

    @Override
    public void prefetch(Connection connection,
                         DatabaseRegistry database,
                         Collection<UUID> ignored,
                         @NotNull InvestigationLoadContext context) {
        // Root module discovers ids; ignores the provided set
        List<InvestigationsTableDao> rows = database.investigations().selectWhere(
                connection,
                "1=1",
                List.of()
        );

        List<UUID> ids = rows.stream()
                .map(InvestigationsTableDao::getUniqueIdentifier)
                .filter(Objects::nonNull)
                .toList();

        Map<UUID, InvestigationsTableDao> byId = rows.stream()
                .filter(r -> r.getUniqueIdentifier() != null)
                .collect(Collectors.toMap(InvestigationsTableDao::getUniqueIdentifier, Function.identity(), (a, b) -> a));

        context.put(BASE_ROWS, rows);
        context.put(INVESTIGATION_UUIDS, ids);
        context.put(BASE_BY_ID, byId);
    }
}
