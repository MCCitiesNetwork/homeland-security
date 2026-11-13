package net.democracycraft.homelandSecurity.internal.util.database.mapper;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * The {@code fights} table.
 */
public interface FightMapper {

    /** Written once; a fight already stored is left as it is. */
    @Insert("""
            INSERT INTO `fights`
                (`investigation_uuid`, `fight_unique_identifier`, `fight_start_epoch_ms`, `fight_end_epoch_ms`)
            VALUES (#{investigationUuid}, #{fightUniqueIdentifier}, #{fightStartEpochMs}, #{fightEndEpochMs})
            ON DUPLICATE KEY UPDATE `fight_unique_identifier` = `fight_unique_identifier`
            """)
    void insertIfAbsent(@NotNull FightRow row);

    String COLUMNS = "f.`investigation_uuid`, f.`fight_unique_identifier`, f.`fight_start_epoch_ms`, f.`fight_end_epoch_ms`";

    /**
     * Every fight of the cases in scope, in one query, ordered by fight within a case. A case has
     * one fight; should it have two, the load keeps the first in this order.
     */
    @Select("<script>SELECT " + COLUMNS + """
             FROM `fights` f
            JOIN `investigations` i ON i.`investigation_unique_identifier` = f.`investigation_uuid`
            """ + LiveCases.IN_SCOPE + """
            ORDER BY f.`investigation_uuid`, f.`fight_unique_identifier`
            </script>""")
    @NotNull List<FightRow> selectIn(@Param("scope") @NotNull CaseScope scope);
}
