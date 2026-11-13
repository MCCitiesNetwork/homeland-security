package net.democracycraft.homelandSecurity.internal.util.database.mapper;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * The {@code item_clues} table.
 */
public interface ItemClueMapper {

    /** Written once; a clue already stored is left as it is. */
    @Insert("""
            INSERT INTO `item_clues`
                (`key_name`, `namespace`, `name`, `description`, `investigation_uuid`, `clue_unique_identifier`,
                 `clue_type`, `world_unique_identifier`, `clue_x_location`, `clue_y_location`, `clue_z_location`,
                 `clue_yaw`, `clue_pitch`, `owner_uuid`, `item_bytes`)
            VALUES (#{keyName}, #{namespace}, #{name}, #{description}, #{investigationUuid}, #{clueUniqueIdentifier},
                    #{clueType}, #{worldUniqueIdentifier}, #{clueXLocation}, #{clueYLocation}, #{clueZLocation},
                    #{clueYaw}, #{cluePitch}, #{ownerUuid}, #{itemBytes})
            ON DUPLICATE KEY UPDATE `clue_unique_identifier` = `clue_unique_identifier`
            """)
    void insertIfAbsent(@NotNull ItemClueRow row);

    String COLUMNS = """
            c.`key_name`, c.`namespace`, c.`name`, c.`description`, c.`investigation_uuid`,
            c.`clue_unique_identifier`, c.`clue_type`, c.`world_unique_identifier`, c.`clue_x_location`,
            c.`clue_y_location`, c.`clue_z_location`, c.`clue_yaw`, c.`clue_pitch`, c.`owner_uuid`,
            c.`item_bytes`
            """;

    /** Every item clue of the cases in scope, in one query. */
    @Select("<script>SELECT " + COLUMNS + """
             FROM `item_clues` c
            JOIN `investigations` i ON i.`investigation_unique_identifier` = c.`investigation_uuid`
            """ + LiveCases.IN_SCOPE + """
            ORDER BY c.`investigation_uuid`, c.`clue_unique_identifier`
            </script>""")
    @NotNull List<ItemClueRow> selectIn(@Param("scope") @NotNull CaseScope scope);
}
