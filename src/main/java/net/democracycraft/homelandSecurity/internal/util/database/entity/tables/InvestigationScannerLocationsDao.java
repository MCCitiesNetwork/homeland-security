package net.democracycraft.homelandSecurity.internal.util.database.entity.tables;

import net.democracycraft.democracyLib.api.database.annotations.Column;
import net.democracycraft.democracyLib.api.database.annotations.PrimaryKey;
import net.democracycraft.democracyLib.api.database.annotations.SqlType;
import net.democracycraft.democracyLib.api.database.annotations.Table;

import java.util.UUID;

@Table("investigation_scanner_locations")
public interface InvestigationScannerLocationsDao {

    @PrimaryKey
    @Column(name = "unique_identifier", type = SqlType.VARCHAR, length = 36)
    UUID getUniqueIdentifier();

    @Column(name = "x_coordinate", type = SqlType.INT)
    int getXCoordinate();

    @Column(name = "y_coordinate", type = SqlType.INT)
    int getYCoordinate();

    @Column(name = "z_coordinate", type = SqlType.INT)
    int getZCoordinate();

    @Column(name = "world_unique_identifier", type = SqlType.VARCHAR, length = 36)
    UUID getWorldUniqueIdentifier();

}
