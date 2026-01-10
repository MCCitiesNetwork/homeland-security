package net.democracycraft.homelandSecurity.internal.util.database.repo.load.modules;

import net.democracycraft.homelandSecurity.internal.util.database.DatabaseRegistry;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.ItemClueDao;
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
 * Loads item clues for investigations.
 */
public final class ItemCluesLoadModule implements InvestigationLoadModule {

    public static final ContextKey<Map<UUID, List<ItemClueDao>>> ITEM_CLUES_BY_INVESTIGATION_UUID =
            new ContextKey<>(new TypeRef<>() {});

    @Override
    public @NotNull String getServiceName() {
        return "item-clues";
    }

    @Override
    public void prefetch(Connection connection,
                         DatabaseRegistry database,
                         Collection<UUID> investigationUuids,
                         InvestigationLoadContext context) {
        List<ItemClueDao> clues = database.itemClues().selectIn(connection, "investigation_uuid", List.copyOf(investigationUuids));

        Map<UUID, List<ItemClueDao>> byInv = new HashMap<>();
        for (ItemClueDao row : clues) {
            byInv.computeIfAbsent(row.getInvestigationUniqueIdentifier(), k -> new ArrayList<>()).add(row);
        }

        context.put(ITEM_CLUES_BY_INVESTIGATION_UUID, byInv);
    }
}
