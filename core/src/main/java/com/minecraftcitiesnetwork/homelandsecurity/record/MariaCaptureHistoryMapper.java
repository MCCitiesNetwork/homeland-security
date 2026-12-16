package com.minecraftcitiesnetwork.homelandsecurity.record;

import java.util.List;
import java.util.UUID;
import org.apache.ibatis.annotations.Arg;
import org.apache.ibatis.annotations.ConstructorArgs;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.jetbrains.annotations.NotNull;

/**
 * {@link CaptureHistoryMapper} for MariaDB and MySQL.
 */
public interface MariaCaptureHistoryMapper extends CaptureHistoryMapper {

    @Override
    @Insert("""
            INSERT INTO `CaptureHistory` (`captureUuid`, `criminalUniqueIdentifier`, `capturedAtEpochMs`,
                `wantedLevelAtCapture`, `capturedByUniqueIdentifier`, `metadata`)
            VALUES (#{entity.captureUuid}, #{entity.criminalUniqueIdentifier}, #{entity.capturedAtEpochMs}, #{entity.wantedLevelAtCapture},
                #{entity.capturedByUniqueIdentifier}, #{entity.metadata})
            ON DUPLICATE KEY UPDATE
                `criminalUniqueIdentifier` = VALUES(`criminalUniqueIdentifier`),
                `capturedAtEpochMs` = VALUES(`capturedAtEpochMs`),
                `wantedLevelAtCapture` = VALUES(`wantedLevelAtCapture`),
                `capturedByUniqueIdentifier` = VALUES(`capturedByUniqueIdentifier`),
                `metadata` = VALUES(`metadata`)
            """)
    void upsert(@Param("entity") @NotNull CaptureHistoryEntity entity);

    @Override
    @Select("""
            SELECT `captureUuid`, `criminalUniqueIdentifier`, `capturedAtEpochMs`, `wantedLevelAtCapture`,
                `capturedByUniqueIdentifier`, `metadata`
            FROM `CaptureHistory`
            WHERE `criminalUniqueIdentifier` = #{criminal}
            """)
    @ConstructorArgs({
            @Arg(column = "captureUuid", javaType = UUID.class),
            @Arg(column = "criminalUniqueIdentifier", javaType = UUID.class),
            @Arg(column = "capturedAtEpochMs", javaType = long.class),
            @Arg(column = "wantedLevelAtCapture", javaType = int.class),
            @Arg(column = "capturedByUniqueIdentifier", javaType = UUID.class),
            @Arg(column = "metadata", javaType = String.class)
    })
    @NotNull List<CaptureHistoryEntity> selectByCriminal(@Param("criminal") @NotNull UUID criminal);

    @Override
    @Delete("""
            DELETE
            FROM `CaptureHistory`
            WHERE `captureUuid` = #{capture}
            """)
    int delete(@Param("capture") @NotNull UUID capture);
}
