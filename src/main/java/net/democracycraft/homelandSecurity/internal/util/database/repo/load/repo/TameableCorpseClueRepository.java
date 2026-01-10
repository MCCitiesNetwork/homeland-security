package net.democracycraft.homelandSecurity.internal.util.database.repo.load.repo;

import net.democracycraft.homelandSecurity.api.data.investigation.clues.corpse.TameableCorpseDto;
import net.democracycraft.homelandSecurity.internal.util.database.MySQLManager;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.crud.TameableCorpseClueTableDaoCrud;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.implementation.TameableCorpseClueTableDaoImp;
import net.democracycraft.homelandSecurity.internal.util.database.repo.ClueType;

import java.sql.Connection;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/** Persistence operations for {@code tameable_corpse_clues}. */
public final class TameableCorpseClueRepository {

    private final MySQLManager mysql;
    private final TameableCorpseClueTableDaoCrud dao;

    public TameableCorpseClueRepository(MySQLManager mysql, TameableCorpseClueTableDaoCrud dao) {
        this.mysql = mysql;
        this.dao = dao;
    }

    /** @deprecated prefer {@link #TameableCorpseClueRepository(MySQLManager, TameableCorpseClueTableDaoCrud)} (use centralized CRUD singletons). */
    @Deprecated
    public TameableCorpseClueRepository(MySQLManager mysql) {
        this(mysql, new TameableCorpseClueTableDaoCrud(mysql));
    }

    public CompletableFuture<Void> insertAsync(UUID investigationUuid, TameableCorpseDto dto) {
        return CompletableFuture.runAsync(() -> insertSync(mysql.getConnection(), investigationUuid, dto));
    }

    public void insertSync(Connection conn, UUID investigationUuid, TameableCorpseDto dto) {
        dao.upsert(conn, toDao(investigationUuid, dto));
    }


    private static TameableCorpseClueTableDaoImp toDao(UUID investigationUuid, TameableCorpseDto dto) {
        var kd = dto.keyedDescribable();
        var loc = dto.location();

        return new TameableCorpseClueTableDaoImp(
                investigationUuid,
                ClueType.TAMEABLE_CORPSE.name(),
                kd.keyValue(),
                kd.keyNamespace(),
                kd.describable().namePlainText(),
                kd.describable().descriptionPlainText(),
                loc.world(),
                loc.x(),
                loc.y(),
                loc.z(),
                null,
                null,
                null,
                dto.getUniqueIdentifier(),
                dto.getTimeOfDeath().toEpochMilliUtc(),
                dto.getEntityUniqueIdentifier(),
                dto.getEntityType(),
                dto.getTameableOwnerUniqueIdentifier().toString(),
                dto.getPetSerializedComponentName(),
                dto.getCollarColor()
        );
    }

}
