package net.democracycraft.homelandSecurity.internal.util.database.mapper;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * The {@code murder-investigations} table. The name has a hyphen, so it is always quoted.
 */
public interface MurderInvestigationMapper {

    /** Written once when the case is first saved; a row already stored is left as it is. */
    @Insert("""
            INSERT INTO `murder-investigations`
                (`investigation_unique_identifier`, `is_self_defence`, `corpse_clue_investigation_uuid`, `death_cause`)
            VALUES (#{investigationUniqueIdentifier}, #{selfDefence}, #{corpseClueInvestigationUuid}, #{deathCause})
            ON DUPLICATE KEY UPDATE `investigation_unique_identifier` = `investigation_unique_identifier`
            """)
    void insertIfAbsent(@NotNull MurderInvestigationRow row);

    String COLUMNS = """
            m.`investigation_unique_identifier`, m.`is_self_defence` AS `self_defence`,
            m.`corpse_clue_investigation_uuid`, m.`death_cause`
            """;

    /** Every row of the cases in scope, in one query. */
    @Select("<script>SELECT " + COLUMNS + """
             FROM `murder-investigations` m
            JOIN `investigations` i ON i.`investigation_unique_identifier` = m.`investigation_unique_identifier`
            """ + LiveCases.IN_SCOPE + "</script>")
    @NotNull List<MurderInvestigationRow> selectIn(@Param("scope") @NotNull CaseScope scope);
}
