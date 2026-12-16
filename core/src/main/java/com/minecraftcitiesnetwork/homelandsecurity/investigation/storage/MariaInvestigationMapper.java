package com.minecraftcitiesnetwork.homelandsecurity.investigation.storage;

import java.util.List;
import java.util.UUID;
import org.apache.ibatis.annotations.Arg;
import org.apache.ibatis.annotations.ConstructorArgs;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.jetbrains.annotations.NotNull;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.CaseScope;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.LiveCases;

/**
 * {@link InvestigationMapper} for MariaDB and MySQL.
 */
public interface MariaInvestigationMapper extends InvestigationMapper {

    @Override
    @Insert("""
            INSERT INTO `Investigation`
                (`titlePlainText`, `status`, `createdAtEpochMs`, `investigationType`, `investigationUniqueIdentifier`)
            VALUES (#{entity.titlePlainText}, #{entity.status}, #{entity.createdAtEpochMs}, #{entity.investigationType},
                    #{entity.investigationUniqueIdentifier})
            ON DUPLICATE KEY UPDATE
                `titlePlainText` = VALUES(`titlePlainText`),
                `status` = VALUES(`status`),
                `investigationType` = VALUES(`investigationType`)
            """)
    void upsert(@Param("entity") @NotNull InvestigationEntity entity);

    @NotNull String COLUMNS = """
            i.`titlePlainText`, i.`status`, i.`createdAtEpochMs`, i.`investigationType`,
            i.`investigationUniqueIdentifier`
            """;

    @Override
    @Select("<script>SELECT " + COLUMNS + " FROM `Investigation` i" + LiveCases.IN_SCOPE + "</script>")
    @ConstructorArgs({
            @Arg(column = "titlePlainText", javaType = String.class),
            @Arg(column = "status", javaType = String.class),
            @Arg(column = "createdAtEpochMs", javaType = long.class),
            @Arg(column = "investigationType", javaType = String.class),
            @Arg(column = "investigationUniqueIdentifier", javaType = UUID.class)
    })
    @NotNull List<InvestigationEntity> selectIn(@Param("scope") @NotNull CaseScope scope);

    @Override
    @Delete("""
            DELETE
            FROM `Investigation`
            WHERE `investigationUniqueIdentifier` = #{id}
            """)
    int deleteById(@Param("id") @NotNull UUID id);
}
