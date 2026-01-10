package net.democracycraft.homelandSecurity.internal.util.database.repo.load.repo;

import net.democracycraft.homelandSecurity.api.data.KeyedDescribableDto;
import net.democracycraft.homelandSecurity.api.data.LocationDto;
import net.democracycraft.homelandSecurity.api.data.investigation.clues.ItemClueDto;
import net.democracycraft.homelandSecurity.internal.util.database.MySQLManager;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.crud.ItemClueDaoCrud;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.implementation.ItemClueDaoImp;
import net.democracycraft.homelandSecurity.internal.util.database.repo.ClueType;

import java.sql.Connection;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/** Persistence for {@code item_clues}. */
public final class ItemClueRepository {

    private final MySQLManager mysql;
    private final ItemClueDaoCrud dao;

    public ItemClueRepository(MySQLManager mysql, ItemClueDaoCrud dao) {
        this.mysql = mysql;
        this.dao = dao;
    }

    /** @deprecated prefer {@link #ItemClueRepository(MySQLManager, ItemClueDaoCrud)} (use centralized CRUD singletons). */
    @Deprecated
    public ItemClueRepository(MySQLManager mysql) {
        this(mysql, new ItemClueDaoCrud(mysql));
    }

    public CompletableFuture<Void> insertAsync(UUID investigationUuid, ItemClueDto dto) {
        return CompletableFuture.runAsync(() -> mysql.withConnection(conn -> {
            dao.upsert(conn, toEntity(investigationUuid, dto));
            return null;
        }));
    }

    public void insertSync(Connection conn, UUID investigationUuid, ItemClueDto dto) {
        dao.upsert(conn, toEntity(investigationUuid, dto));
    }

    private static ItemClueDaoImp toEntity(UUID investigationUuid, ItemClueDto dto) {
        KeyedDescribableDto keyedDescribableDto = dto.keyedDescribable();
        LocationDto loc = dto.location();

        return new ItemClueDaoImp(
                dto.getUniqueIdentifier(),
                investigationUuid,
                dto.clueOwnerUniqueIdentifier(),
                ClueType.ITEM.name(),
                keyedDescribableDto.keyValue(),
                keyedDescribableDto.keyNamespace(),
                keyedDescribableDto.describable().namePlainText(),
                keyedDescribableDto.describable().descriptionPlainText(),
                loc.world(),
                loc.x(),
                loc.y(),
                loc.z(),
                null,
                null,
                dto.itemBytes()
        );
    }
}
