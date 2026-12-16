package com.minecraftcitiesnetwork.homelandsecurity.investigation.storage;

import java.util.List;
import java.util.UUID;
import org.apache.ibatis.annotations.Arg;
import org.apache.ibatis.annotations.ConstructorArgs;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.jetbrains.annotations.NotNull;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.CaseScope;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.LiveCases;

/**
 * {@link DetectiveMapper} for MariaDB and MySQL.
 */
public interface MariaDetectiveMapper extends DetectiveMapper {

    @Override
    @Insert("""
            INSERT INTO `InvestigationDetective`
                (`assignmentUniqueIdentifier`, `investigationUniqueIdentifier`, `detectiveUniqueIdentifier`, `progress`)
            VALUES (#{entity.assignmentUniqueIdentifier}, #{entity.investigationUniqueIdentifier}, #{entity.detectiveUniqueIdentifier}, #{entity.progress})
            """)
    void insert(@Param("entity") @NotNull DetectiveEntity entity);

    @Override
    @Select("""
            SELECT `assignmentUniqueIdentifier`, `investigationUniqueIdentifier`, `detectiveUniqueIdentifier`, `progress`
            FROM `InvestigationDetective`
            WHERE `investigationUniqueIdentifier` = #{investigation}
            """)
    @ConstructorArgs({
            @Arg(column = "assignmentUniqueIdentifier", javaType = UUID.class),
            @Arg(column = "investigationUniqueIdentifier", javaType = UUID.class),
            @Arg(column = "detectiveUniqueIdentifier", javaType = UUID.class),
            @Arg(column = "progress", javaType = int.class)
    })
    @NotNull List<DetectiveEntity> selectByInvestigation(@Param("investigation") @NotNull UUID investigation);

    @NotNull String COLUMNS = """
            d.`assignmentUniqueIdentifier`, d.`investigationUniqueIdentifier`,
            d.`detectiveUniqueIdentifier`, d.`progress`
            """;

    @Override
    @Select("<script>SELECT " + COLUMNS + """
             FROM `InvestigationDetective` d
            JOIN `Investigation` i ON i.`investigationUniqueIdentifier` = d.`investigationUniqueIdentifier`
            """ + LiveCases.IN_SCOPE + """
            ORDER BY d.`investigationUniqueIdentifier`, d.`assignmentUniqueIdentifier`
            </script>""")
    @ConstructorArgs({
            @Arg(column = "assignmentUniqueIdentifier", javaType = UUID.class),
            @Arg(column = "investigationUniqueIdentifier", javaType = UUID.class),
            @Arg(column = "detectiveUniqueIdentifier", javaType = UUID.class),
            @Arg(column = "progress", javaType = int.class)
    })
    @NotNull List<DetectiveEntity> selectIn(@Param("scope") @NotNull CaseScope scope);

    @Override
    @Update("""
            UPDATE `InvestigationDetective`
            SET `progress` = #{progress}
            WHERE `assignmentUniqueIdentifier` = #{assignment}
            """)
    void updateProgress(@Param("assignment") @NotNull UUID assignment, @Param("progress") int progress);

    @Override
    @Delete("""
            DELETE
            FROM `InvestigationDetective`
            WHERE `assignmentUniqueIdentifier` = #{assignment}
            """)
    void deleteByAssignment(@Param("assignment") @NotNull UUID assignment);
}
