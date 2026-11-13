package net.democracycraft.homelandSecurity.internal.util.database.mapper;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.UUID;

/**
 * The {@code investigations} table. Deleting a row cascades over every child table.
 */
public interface InvestigationMapper {

    /**
     * Inserts the case, or updates the one already stored. The creation time is written once and
     * never overwritten: a case is opened once, and a save carrying a wrong time must not move it.
     */
    @Insert("""
            INSERT INTO `investigations`
                (`title_plain_text`, `status`, `created_at_epoch_ms`, `investigation_type`, `investigation_unique_identifier`)
            VALUES (#{titlePlainText}, #{status}, #{createdAtEpochMs}, #{investigationType}, #{investigationUniqueIdentifier})
            ON DUPLICATE KEY UPDATE
                `title_plain_text` = VALUES(`title_plain_text`),
                `status` = VALUES(`status`),
                `investigation_type` = VALUES(`investigation_type`)
            """)
    void upsert(@NotNull InvestigationRow row);

    String COLUMNS = """
            i.`title_plain_text`, i.`status`, i.`created_at_epoch_ms`, i.`investigation_type`,
            i.`investigation_unique_identifier`
            """;

    /** Every case in scope, in one query. */
    @Select("<script>SELECT " + COLUMNS + " FROM `investigations` i" + LiveCases.IN_SCOPE + "</script>")
    @NotNull List<InvestigationRow> selectIn(@Param("scope") @NotNull CaseScope scope);

    @Delete("DELETE FROM `investigations` WHERE `investigation_unique_identifier` = #{id}")
    int deleteById(@Param("id") @NotNull UUID id);
}
