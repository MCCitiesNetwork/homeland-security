package com.minecraftcitiesnetwork.homelandsecurity.tool.scanner;

import java.util.List;
import java.util.UUID;
import org.apache.ibatis.annotations.Arg;
import org.apache.ibatis.annotations.ConstructorArgs;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.jetbrains.annotations.NotNull;

/**
 * {@link InvestigationScannerLocationMapper} for MariaDB and MySQL.
 */
public interface MariaInvestigationScannerLocationMapper extends InvestigationScannerLocationMapper {

    @Override
    @Insert("""
            INSERT INTO `InvestigationScannerLocation`
                (`uniqueIdentifier`, `xCoordinate`, `yCoordinate`, `zCoordinate`, `worldUniqueIdentifier`)
            VALUES (#{entity.uniqueIdentifier}, #{entity.xCoordinate}, #{entity.yCoordinate}, #{entity.zCoordinate}, #{entity.worldUniqueIdentifier})
            """)
    void insert(@Param("entity") @NotNull InvestigationScannerLocationEntity entity);

    @Override
    @Select("""
            SELECT `uniqueIdentifier`, `xCoordinate`, `yCoordinate`, `zCoordinate`, `worldUniqueIdentifier`
            FROM `InvestigationScannerLocation`
            """)
    @ConstructorArgs({
            @Arg(column = "uniqueIdentifier", javaType = UUID.class),
            @Arg(column = "xCoordinate", javaType = int.class),
            @Arg(column = "yCoordinate", javaType = int.class),
            @Arg(column = "zCoordinate", javaType = int.class),
            @Arg(column = "worldUniqueIdentifier", javaType = UUID.class)
    })
    @NotNull List<InvestigationScannerLocationEntity> selectAll();

    @Override
    @Delete("""
            DELETE FROM `InvestigationScannerLocation`
            WHERE `worldUniqueIdentifier` = #{world}
              AND `xCoordinate` = #{x} AND `yCoordinate` = #{y} AND `zCoordinate` = #{z}
            LIMIT 1
            """)
    int deleteAt(@Param("world") @NotNull UUID world, @Param("x") int x, @Param("y") int y, @Param("z") int z);
}
