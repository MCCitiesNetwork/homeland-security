package net.democracycraft.homelandSecurity.internal.util.database.mapper;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.UUID;

/**
 * The {@code investigation_detectives} table.
 */
public interface DetectiveMapper {

    @Insert("""
            INSERT INTO `investigation_detectives`
                (`assignment_unique_identifier`, `investigation_unique_identifier`, `detective_unique_identifier`, `progress`)
            VALUES (#{assignmentUniqueIdentifier}, #{investigationUniqueIdentifier}, #{detectiveUniqueIdentifier}, #{progress})
            """)
    void insert(@NotNull DetectiveRow row);

    @Select("""
            SELECT `assignment_unique_identifier`, `investigation_unique_identifier`, `detective_unique_identifier`, `progress`
            FROM `investigation_detectives`
            WHERE `investigation_unique_identifier` = #{investigation}
            """)
    @NotNull List<DetectiveRow> selectByInvestigation(@Param("investigation") @NotNull UUID investigation);

    String COLUMNS = """
            d.`assignment_unique_identifier`, d.`investigation_unique_identifier`,
            d.`detective_unique_identifier`, d.`progress`
            """;

    /** Every assignment of the cases in scope, in one query. */
    @Select("<script>SELECT " + COLUMNS + """
             FROM `investigation_detectives` d
            JOIN `investigations` i ON i.`investigation_unique_identifier` = d.`investigation_unique_identifier`
            """ + LiveCases.IN_SCOPE + """
            ORDER BY d.`investigation_unique_identifier`, d.`assignment_unique_identifier`
            </script>""")
    @NotNull List<DetectiveRow> selectIn(@Param("scope") @NotNull CaseScope scope);

    @Update("UPDATE `investigation_detectives` SET `progress` = #{progress} WHERE `assignment_unique_identifier` = #{assignment}")
    void updateProgress(@Param("assignment") @NotNull UUID assignment, @Param("progress") int progress);

    @Delete("DELETE FROM `investigation_detectives` WHERE `assignment_unique_identifier` = #{assignment}")
    void deleteByAssignment(@Param("assignment") @NotNull UUID assignment);
}
