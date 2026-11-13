package net.democracycraft.homelandSecurity.internal.util.database.mapper;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.UUID;

/**
 * {@code investigation_scanner_locations}.
 */
public interface InvestigationScannerLocationMapper {

    @Insert("""
            INSERT INTO `investigation_scanner_locations`
                (`unique_identifier`, `x_coordinate`, `y_coordinate`, `z_coordinate`, `world_unique_identifier`)
            VALUES (#{uniqueIdentifier}, #{xCoordinate}, #{yCoordinate}, #{zCoordinate}, #{worldUniqueIdentifier})
            """)
    void insert(@NotNull InvestigationScannerLocationRow row);

    @Select("""
            SELECT `unique_identifier`, `x_coordinate`, `y_coordinate`, `z_coordinate`, `world_unique_identifier`
            FROM `investigation_scanner_locations`
            """)
    @NotNull List<InvestigationScannerLocationRow> selectAll();

    /**
     * Deletes one scanner standing on this block. Registering refuses a block that already has one,
     * so there is never more than one to choose between.
     */
    @Delete("""
            DELETE FROM `investigation_scanner_locations`
            WHERE `world_unique_identifier` = #{world}
              AND `x_coordinate` = #{x} AND `y_coordinate` = #{y} AND `z_coordinate` = #{z}
            LIMIT 1
            """)
    int deleteAt(@Param("world") @NotNull UUID world, @Param("x") int x, @Param("y") int y, @Param("z") int z);
}
