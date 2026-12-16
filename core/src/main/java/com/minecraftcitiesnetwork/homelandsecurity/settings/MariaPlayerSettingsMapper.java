package com.minecraftcitiesnetwork.homelandsecurity.settings;

import java.util.Optional;
import java.util.UUID;
import org.apache.ibatis.annotations.Arg;
import org.apache.ibatis.annotations.ConstructorArgs;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.jetbrains.annotations.NotNull;

/**
 * {@link PlayerSettingsMapper} for MariaDB and MySQL.
 */
public interface MariaPlayerSettingsMapper extends PlayerSettingsMapper {

    @Override
    @Select("""
            SELECT playerUniqueIdentifier, performanceMode, consentToKills
            FROM PlayerSettings
            WHERE playerUniqueIdentifier = #{player}
            """)
    @ConstructorArgs({
            @Arg(column = "playerUniqueIdentifier", javaType = UUID.class),
            @Arg(column = "performanceMode", javaType = boolean.class),
            @Arg(column = "consentToKills", javaType = boolean.class)
    })
    @NotNull Optional<PlayerSettingsEntity> select(@Param("player") @NotNull UUID player);

    @Override
    @Insert("""
            INSERT INTO PlayerSettings (playerUniqueIdentifier, performanceMode, consentToKills)
            VALUES (#{player}, #{performanceMode}, #{consentIfNew})
            ON DUPLICATE KEY UPDATE
                performanceMode = VALUES(performanceMode)
            """)
    void setPerformanceMode(@Param("player") @NotNull UUID player, @Param("performanceMode") boolean performanceMode,
                            @Param("consentIfNew") boolean consentIfNew);

    @Override
    @Insert("""
            INSERT INTO PlayerSettings (playerUniqueIdentifier, performanceMode, consentToKills)
            VALUES (#{player}, #{performanceModeIfNew}, #{consentToKills})
            ON DUPLICATE KEY UPDATE
                consentToKills = VALUES(consentToKills)
            """)
    void setConsentToKills(@Param("player") @NotNull UUID player, @Param("consentToKills") boolean consentToKills,
                           @Param("performanceModeIfNew") boolean performanceModeIfNew);
}
