package net.democracycraft.homelandSecurity.internal.util.database.mapper;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/**
 * The two corpse tables, {@code player_corpse_clues} and {@code tameable_corpse_clues}.
 */
public interface CorpseClueMapper {

    String PLAYER_COLUMNS = """
            c.`key_name`, c.`namespace`, c.`name`, c.`description`, c.`investigation_uuid`,
            c.`clue_unique_identifier`, c.`clue_type`, c.`world_unique_identifier`, c.`clue_x_location`,
            c.`clue_y_location`, c.`clue_z_location`, c.`clue_yaw`, c.`clue_pitch`,
            c.`owner_entity_unique_identifier`, c.`time_of_death_epoch_ms`, c.`skin_value`, c.`skin_signature`
            """;

    String TAMEABLE_COLUMNS = """
            c.`key_name`, c.`namespace`, c.`name`, c.`description`, c.`investigation_uuid`,
            c.`clue_unique_identifier`, c.`clue_type`, c.`world_unique_identifier`, c.`clue_x_location`,
            c.`clue_y_location`, c.`clue_z_location`, c.`clue_yaw`, c.`clue_pitch`,
            c.`owner_entity_unique_identifier`, c.`time_of_death_epoch_ms`, c.`entity_uuid`, c.`entity_type`,
            c.`tameable_owner_uuid`, c.`pet_serialized_component_name`, c.`collar_color`
            """;

    /** Written once; a corpse already stored is left as it is, skin included. */
    @Insert("""
            INSERT INTO `player_corpse_clues`
                (`key_name`, `namespace`, `name`, `description`, `investigation_uuid`, `clue_unique_identifier`,
                 `clue_type`, `world_unique_identifier`, `clue_x_location`, `clue_y_location`, `clue_z_location`,
                 `clue_yaw`, `clue_pitch`, `owner_entity_unique_identifier`, `time_of_death_epoch_ms`,
                 `skin_value`, `skin_signature`)
            VALUES (#{keyName}, #{namespace}, #{name}, #{description}, #{investigationUuid}, #{clueUniqueIdentifier},
                    #{clueType}, #{worldUniqueIdentifier}, #{clueXLocation}, #{clueYLocation}, #{clueZLocation},
                    #{clueYaw}, #{cluePitch}, #{ownerEntityUniqueIdentifier}, #{timeOfDeathEpochMs},
                    #{skinValue}, #{skinSignature})
            ON DUPLICATE KEY UPDATE `clue_unique_identifier` = `clue_unique_identifier`
            """)
    void insertPlayerIfAbsent(@NotNull PlayerCorpseClueRow row);

    /** Written once; a corpse already stored is left as it is. */
    @Insert("""
            INSERT INTO `tameable_corpse_clues`
                (`key_name`, `namespace`, `name`, `description`, `investigation_uuid`, `clue_unique_identifier`,
                 `clue_type`, `world_unique_identifier`, `clue_x_location`, `clue_y_location`, `clue_z_location`,
                 `clue_yaw`, `clue_pitch`, `owner_entity_unique_identifier`, `time_of_death_epoch_ms`,
                 `entity_uuid`, `entity_type`, `tameable_owner_uuid`, `pet_serialized_component_name`, `collar_color`)
            VALUES (#{keyName}, #{namespace}, #{name}, #{description}, #{investigationUuid}, #{clueUniqueIdentifier},
                    #{clueType}, #{worldUniqueIdentifier}, #{clueXLocation}, #{clueYLocation}, #{clueZLocation},
                    #{clueYaw}, #{cluePitch}, #{ownerEntityUniqueIdentifier}, #{timeOfDeathEpochMs},
                    #{entityUuid}, #{entityType}, #{tameableOwnerUuid}, #{petSerializedComponentName}, #{collarColor})
            ON DUPLICATE KEY UPDATE `clue_unique_identifier` = `clue_unique_identifier`
            """)
    void insertTameableIfAbsent(@NotNull TameableCorpseClueRow row);

    /** Every player corpse of the cases in scope, in one query. */
    @Select("<script>SELECT " + PLAYER_COLUMNS + """
             FROM `player_corpse_clues` c
            JOIN `investigations` i ON i.`investigation_unique_identifier` = c.`investigation_uuid`
            """ + LiveCases.IN_SCOPE + """
            ORDER BY c.`investigation_uuid`, c.`clue_unique_identifier`
            </script>""")
    @NotNull List<PlayerCorpseClueRow> selectPlayerCorpsesIn(@Param("scope") @NotNull CaseScope scope);

    /** Every pet corpse of the cases in scope, in one query. */
    @Select("<script>SELECT " + TAMEABLE_COLUMNS + """
             FROM `tameable_corpse_clues` c
            JOIN `investigations` i ON i.`investigation_unique_identifier` = c.`investigation_uuid`
            """ + LiveCases.IN_SCOPE + """
            ORDER BY c.`investigation_uuid`, c.`clue_unique_identifier`
            </script>""")
    @NotNull List<TameableCorpseClueRow> selectTameableCorpsesIn(@Param("scope") @NotNull CaseScope scope);

    /** Puts a skin on a corpse saved without one. */
    @Update("""
            UPDATE `player_corpse_clues`
            SET `skin_value` = #{value}, `skin_signature` = #{signature}
            WHERE `clue_unique_identifier` = #{corpse}
            """)
    void updatePlayerSkin(@Param("corpse") @NotNull UUID corpse,
                          @Param("value") @NotNull String value,
                          @Param("signature") @Nullable String signature);
}
