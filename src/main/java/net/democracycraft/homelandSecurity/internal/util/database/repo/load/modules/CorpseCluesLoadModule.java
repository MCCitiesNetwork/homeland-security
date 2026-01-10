package net.democracycraft.homelandSecurity.internal.util.database.repo.load.modules;

import net.democracycraft.homelandSecurity.internal.util.database.DatabaseRegistry;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.PlayerCorpseClueTableDao;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.TameableCorpseClueTableDao;
import net.democracycraft.homelandSecurity.internal.util.database.repo.load.ContextKey;
import net.democracycraft.homelandSecurity.internal.util.database.repo.load.InvestigationLoadContext;
import net.democracycraft.homelandSecurity.internal.util.database.repo.load.InvestigationLoadModule;
import net.democracycraft.homelandSecurity.internal.util.database.repo.load.TypeRef;

import java.sql.Connection;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Loads corpse clue rows (player + tameable) for investigations.
 */
public final class CorpseCluesLoadModule implements InvestigationLoadModule {

    public static final ContextKey<Map<UUID, PlayerCorpseClueTableDao>> PLAYER_CORPSE_BY_INVESTIGATION_UUID =
            new ContextKey<>(new TypeRef<>() {});

    public static final ContextKey<Map<UUID, TameableCorpseClueTableDao>> TAMEABLE_CORPSE_BY_INVESTIGATION_UUID =
            new ContextKey<>(new TypeRef<>() {});

    @Override
    public String getServiceName() {
        return "corpse-clues";
    }

    @Override
    public void prefetch(Connection connection,
                         DatabaseRegistry database,
                         Collection<UUID> investigationUuids,
                         InvestigationLoadContext context) {
        Map<UUID, PlayerCorpseClueTableDao> playerByInv = new HashMap<>();
        Map<UUID, TameableCorpseClueTableDao> tameableByInv = new HashMap<>();

        List<PlayerCorpseClueTableDao> players = database.playerCorpseClues().selectIn(connection, "investigation_uuid", List.copyOf(investigationUuids));
        for (PlayerCorpseClueTableDao row : players) {
            playerByInv.put(row.getInvestigationUniqueIdentifier(), row);
        }

        List<TameableCorpseClueTableDao> tameables = database.tameableCorpseClues().selectIn(connection, "investigation_uuid", List.copyOf(investigationUuids));
        for (TameableCorpseClueTableDao row : tameables) {
            tameableByInv.put(row.getInvestigationUniqueIdentifier(), row);
        }

        context.put(PLAYER_CORPSE_BY_INVESTIGATION_UUID, playerByInv);
        context.put(TAMEABLE_CORPSE_BY_INVESTIGATION_UUID, tameableByInv);
    }
}
