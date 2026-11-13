package net.democracycraft.homelandSecurity.internal.util.database.mapper;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/**
 * The {@code attacks} table.
 */
public interface AttackMapper {

    String COLUMNS = """
            a.`unique_identifier`, a.`investigation_uuid`, a.`damage_type`, a.`timestamp_epoch_ms`, a.`victim_uuid`,
            a.`world`, a.`attack_x_location`, a.`attack_y_location`, a.`attack_z_location`, a.`was_hit`, a.`damage`,
            a.`was_lethal`, a.`attacker_uuid`, a.`damager_entity_type`, a.`weapon_bytes`, a.`projectile_bytes`,
            a.`distance`, a.`yaw`, a.`pitch`
            """;

    /** Written once; an attack already stored is left as it is. */
    @Insert("""
            INSERT INTO `attacks`
                (`unique_identifier`, `investigation_uuid`, `damage_type`, `timestamp_epoch_ms`, `victim_uuid`,
                 `world`, `attack_x_location`, `attack_y_location`, `attack_z_location`, `was_hit`, `damage`,
                 `was_lethal`, `attacker_uuid`, `damager_entity_type`, `weapon_bytes`, `projectile_bytes`,
                 `distance`, `yaw`, `pitch`)
            VALUES (#{uniqueIdentifier}, #{investigationUuid}, #{damageType}, #{timestampEpochMs}, #{victimUuid},
                    #{world}, #{attackXLocation}, #{attackYLocation}, #{attackZLocation}, #{wasHit}, #{damage},
                    #{wasLethal}, #{attackerUuid}, #{damagerEntityType}, #{weaponBytes}, #{projectileBytes},
                    #{distance}, #{yaw}, #{pitch})
            ON DUPLICATE KEY UPDATE `unique_identifier` = `unique_identifier`
            """)
    void insertIfAbsent(@NotNull AttackRow row);

    /** Every attack of the cases in scope, in one query. Order is restored on build. */
    @Select("<script>SELECT " + COLUMNS + """
             FROM `attacks` a
            JOIN `investigations` i ON i.`investigation_unique_identifier` = a.`investigation_uuid`
            """ + LiveCases.IN_SCOPE + """
            ORDER BY a.`investigation_uuid`, a.`unique_identifier`
            </script>""")
    @NotNull List<AttackRow> selectIn(@Param("scope") @NotNull CaseScope scope);

    @Select("SELECT " + COLUMNS + " FROM `attacks` a WHERE a.`unique_identifier` = #{id}")
    @Nullable AttackRow selectById(@Param("id") @NotNull UUID id);
}
