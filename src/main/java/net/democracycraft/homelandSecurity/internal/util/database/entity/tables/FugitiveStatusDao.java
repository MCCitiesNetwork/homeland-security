package net.democracycraft.homelandSecurity.internal.util.database.entity.tables;

import net.democracycraft.democracyLib.api.database.annotations.Column;
import net.democracycraft.democracyLib.api.database.annotations.PrimaryKey;
import net.democracycraft.democracyLib.api.database.annotations.SqlType;
import net.democracycraft.democracyLib.api.database.annotations.Table;

import java.util.UUID;

@Table("fugitive_status")
public interface FugitiveStatusDao {

    @Column(name = "player_unique_identifier", nullable = false, type = SqlType.VARCHAR, length = 36)
    @PrimaryKey
    UUID getPlayerUniqueIdentifier();

    @Column(name = "time_as_fugitive", nullable = false, type = SqlType.BIGINT)
    long getTimeAsFugitive();

    @Column(name = "is_fugitive", nullable = false, type = SqlType.BOOLEAN)
    boolean isFugitive();


}
