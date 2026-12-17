package com.minecraftcitiesnetwork.homelandsecurity.record.voiding;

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

/**
 * {@link RecordVoidMapper} for MariaDB and MySQL.
 */
public interface MariaRecordVoidMapper extends RecordVoidMapper {

    @Override
    @Insert("""
            INSERT INTO `RecordVoid`
                (`voidUuid`, `voidKind`, `investigationUniqueIdentifier`, `voidedAtEpochMs`,
                 `voidedByUniqueIdentifier`, `reason`, `recordsErased`, `jailingsErased`,
                 `playersReleased`, `fineCentsCancelled`, `reviewedAtEpochMs`,
                 `reviewedByUniqueIdentifier`)
            VALUES (#{entity.voidUuid}, #{entity.voidKind}, #{entity.investigationUniqueIdentifier}, #{entity.voidedAtEpochMs},
                    #{entity.voidedByUniqueIdentifier}, #{entity.reason}, #{entity.recordsErased}, #{entity.jailingsErased},
                    #{entity.playersReleased}, #{entity.fineCentsCancelled}, #{entity.reviewedAtEpochMs},
                    #{entity.reviewedByUniqueIdentifier})
            """)
    void insertVoid(@Param("entity") @NotNull RecordVoidEntity entity);

    @Override
    @Insert("""
            INSERT INTO `RecordVoidCharge`
                (`changeUuid`, `voidUuid`, `criminalUniqueIdentifier`, `investigationUniqueIdentifier`,
                 `changedAtEpochMs`, `wantedPoints`, `sentenceMinutes`, `fineCents`, `reason`,
                 `judgedWindowMs`, `judgedShare`, `judgedDefendOthers`, `judgedStepInGraceMs`, `victimUniqueIdentifier`)
            VALUES (#{entity.changeUuid}, #{entity.voidUuid}, #{entity.criminalUniqueIdentifier}, #{entity.investigationUniqueIdentifier},
                    #{entity.changedAtEpochMs}, #{entity.wantedPoints}, #{entity.sentenceMinutes}, #{entity.fineCents}, #{entity.reason},
                    #{entity.judgedWindowMs}, #{entity.judgedShare}, #{entity.judgedDefendOthers},
                    #{entity.judgedStepInGraceMs}, #{entity.victimUniqueIdentifier})
            """)
    void insertCharge(@Param("entity") @NotNull RecordVoidChargeEntity entity);

    @Override
    @Update("""
            UPDATE `RecordVoid`
            SET `recordsErased` = TRUE
            WHERE `voidUuid` = #{id}
            """)
    int markRecordsErased(@Param("id") @NotNull UUID voidUuid);

    @Override
    @Update("""
            UPDATE `RecordVoid`
            SET `reviewedAtEpochMs` = #{at}, `reviewedByUniqueIdentifier` = #{by}
            WHERE `voidUuid` = #{id} AND `reviewedAtEpochMs` IS NULL
            """)
    int markUpheld(@Param("id") @NotNull UUID voidUuid, @Param("at") long reviewedAtEpochMs,
            @Param("by") @NotNull UUID reviewedBy);

    @Override
    @Select("""
            SELECT `voidUuid`, `voidKind`, `investigationUniqueIdentifier`, `voidedAtEpochMs`,
                   `voidedByUniqueIdentifier`, `reason`, `recordsErased`, `jailingsErased`,
                   `playersReleased`, `fineCentsCancelled`, `reviewedAtEpochMs`,
                   `reviewedByUniqueIdentifier`
            FROM `RecordVoid`
            ORDER BY `voidedAtEpochMs` DESC
            """)
    @ConstructorArgs({
            @Arg(column = "voidUuid", javaType = UUID.class),
            @Arg(column = "voidKind", javaType = String.class),
            @Arg(column = "investigationUniqueIdentifier", javaType = UUID.class),
            @Arg(column = "voidedAtEpochMs", javaType = long.class),
            @Arg(column = "voidedByUniqueIdentifier", javaType = UUID.class),
            @Arg(column = "reason", javaType = String.class),
            @Arg(column = "recordsErased", javaType = boolean.class),
            @Arg(column = "jailingsErased", javaType = int.class),
            @Arg(column = "playersReleased", javaType = int.class),
            @Arg(column = "fineCentsCancelled", javaType = long.class),
            @Arg(column = "reviewedAtEpochMs", javaType = Long.class),
            @Arg(column = "reviewedByUniqueIdentifier", javaType = UUID.class)
    })
    @NotNull List<RecordVoidEntity> selectAll();

    @Override
    @Select("""
            SELECT `changeUuid`, `voidUuid`, `criminalUniqueIdentifier`, `investigationUniqueIdentifier`,
                   `changedAtEpochMs`, `wantedPoints`, `sentenceMinutes`, `fineCents`, `reason`,
                   `judgedWindowMs`, `judgedShare`, `judgedDefendOthers`, `judgedStepInGraceMs`, `victimUniqueIdentifier`
            FROM `RecordVoidCharge`
            WHERE `voidUuid` = #{id}
            ORDER BY `changedAtEpochMs`
            """)
    @ConstructorArgs({
            @Arg(column = "changeUuid", javaType = UUID.class),
            @Arg(column = "voidUuid", javaType = UUID.class),
            @Arg(column = "criminalUniqueIdentifier", javaType = UUID.class),
            @Arg(column = "investigationUniqueIdentifier", javaType = UUID.class),
            @Arg(column = "changedAtEpochMs", javaType = long.class),
            @Arg(column = "wantedPoints", javaType = int.class),
            @Arg(column = "sentenceMinutes", javaType = Integer.class),
            @Arg(column = "fineCents", javaType = Long.class),
            @Arg(column = "reason", javaType = String.class),
            @Arg(column = "judgedWindowMs", javaType = Long.class),
            @Arg(column = "judgedShare", javaType = Double.class),
            @Arg(column = "judgedDefendOthers", javaType = Boolean.class),
            @Arg(column = "judgedStepInGraceMs", javaType = Long.class),
            @Arg(column = "victimUniqueIdentifier", javaType = UUID.class)
    })
    @NotNull List<RecordVoidChargeEntity> selectCharges(@Param("id") @NotNull UUID voidUuid);

    @Override
    @Select("""
            SELECT `voidUuid`, `criminalUniqueIdentifier`
            FROM `RecordVoidCharge`
            """)
    @ConstructorArgs({
            @Arg(column = "voidUuid", javaType = UUID.class),
            @Arg(column = "criminalUniqueIdentifier", javaType = UUID.class)
    })
    @NotNull List<VoidChargeHolderEntity> selectChargeHolders();

    @Override
    @Delete("""
            DELETE
            FROM `RecordVoid`
            WHERE `voidUuid` = #{id}
            """)
    int deleteVoid(@Param("id") @NotNull UUID voidUuid);
}
