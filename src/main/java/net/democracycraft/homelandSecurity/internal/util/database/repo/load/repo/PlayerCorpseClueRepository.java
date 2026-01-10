package net.democracycraft.homelandSecurity.internal.util.database.repo.load.repo;

import net.democracycraft.homelandSecurity.api.data.investigation.clues.corpse.PlayerCorpseDto;
import net.democracycraft.homelandSecurity.internal.util.database.MySQLManager;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.crud.PlayerCorpseClueTableDaoCrud;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.implementation.PlayerCorpseClueTableDaoImp;
import net.democracycraft.homelandSecurity.internal.util.database.repo.ClueType;

import java.sql.Connection;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/** Persistence operations for {@code player_corpse_clues}. */
public final class PlayerCorpseClueRepository {

    private final MySQLManager mysql;
    private final PlayerCorpseClueTableDaoCrud dao;

    public PlayerCorpseClueRepository(MySQLManager mysql, PlayerCorpseClueTableDaoCrud dao) {
        this.mysql = mysql;
        this.dao = dao;
    }

    /** @deprecated prefer {@link #PlayerCorpseClueRepository(MySQLManager, PlayerCorpseClueTableDaoCrud)} (use centralized CRUD singletons). */
    @Deprecated
    public PlayerCorpseClueRepository(MySQLManager mysql) {
        this(mysql, new PlayerCorpseClueTableDaoCrud(mysql));
    }

    public CompletableFuture<Void> insertAsync(UUID investigationUuid, PlayerCorpseDto dto) {
        return CompletableFuture.runAsync(() -> insertSync(mysql.getConnection(), investigationUuid, dto));
    }

    public void insertSync(Connection conn, UUID investigationUuid, PlayerCorpseDto dto) {
        dao.upsert(conn, toDao(investigationUuid, dto));
    }

    private static PlayerCorpseClueTableDaoImp toDao(UUID investigationUuid, PlayerCorpseDto dto) {
        var keyedDescribableDto = dto.keyedDescribable();
        var location = dto.location();

        return new PlayerCorpseClueTableDaoImp(
                investigationUuid,
                ClueType.PLAYER_CORPSE.name(),
                keyedDescribableDto.keyValue(),
                keyedDescribableDto.keyNamespace(),
                keyedDescribableDto.describable().namePlainText(),
                keyedDescribableDto.describable().descriptionPlainText(),
                location.world(),
                location.x(),
                location.y(),
                location.z(),
                null,
                null,
                dto.getEntityUniqueIdentifier(),
                dto.getUniqueIdentifier(),
                dto.getTimeOfDeath().toEpochMilliUtc()
        );
    }

}
