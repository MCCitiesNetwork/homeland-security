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
 * Reads and writes {@code record_voids} and {@code record_void_charges}.
 * <p>
 * The inserts are plain {@code INSERT}s, not upserts. A void is written once, and a charge can be
 * in one void only: when two DHS members void the same charge at once, the second transaction must
 * fail on the primary key rather than overwrite the first.
 */
public interface RecordVoidMapper {

    @Insert("""
            INSERT INTO `record_voids`
                (`void_uuid`, `void_kind`, `investigation_unique_identifier`, `voided_at_epoch_ms`,
                 `voided_by_unique_identifier`, `reason`, `records_erased`, `jailings_erased`,
                 `players_released`, `fine_cents_cancelled`, `reviewed_at_epoch_ms`,
                 `reviewed_by_unique_identifier`)
            VALUES (#{voidUuid}, #{voidKind}, #{investigationUniqueIdentifier}, #{voidedAtEpochMs},
                    #{voidedByUniqueIdentifier}, #{reason}, #{recordsErased}, #{jailingsErased},
                    #{playersReleased}, #{fineCentsCancelled}, #{reviewedAtEpochMs},
                    #{reviewedByUniqueIdentifier})
            """)
    void insertVoid(@NotNull RecordVoidRow row);

    @Insert("""
            INSERT INTO `record_void_charges`
                (`change_uuid`, `void_uuid`, `criminal_unique_identifier`, `investigation_unique_identifier`,
                 `changed_at_epoch_ms`, `wanted_points`, `sentence_minutes`, `fine_cents`, `reason`)
            VALUES (#{changeUuid}, #{voidUuid}, #{criminalUniqueIdentifier}, #{investigationUniqueIdentifier},
                    #{changedAtEpochMs}, #{wantedPoints}, #{sentenceMinutes}, #{fineCents}, #{reason})
            """)
    void insertCharge(@NotNull RecordVoidChargeRow row);

    /** Notes that the void's charges are off the records. Returns the rows changed: one, or none. */
    @Update("UPDATE `record_voids` SET `records_erased` = TRUE WHERE `void_uuid` = #{id}")
    int markRecordsErased(@Param("id") @NotNull UUID voidUuid);

    /**
     * Notes that a reviewer upheld the void. Returns the rows changed: one, or none when the void is
     * gone or somebody upheld it first. The first reviewer's mark is kept.
     */
    @Update("""
            UPDATE `record_voids`
            SET `reviewed_at_epoch_ms` = #{at}, `reviewed_by_unique_identifier` = #{by}
            WHERE `void_uuid` = #{id} AND `reviewed_at_epoch_ms` IS NULL
            """)
    int markUpheld(@Param("id") @NotNull UUID voidUuid, @Param("at") long reviewedAtEpochMs,
            @Param("by") @NotNull UUID reviewedBy);

    /** Every void, newest first. */
    @Select("""
            SELECT `void_uuid`, `void_kind`, `investigation_unique_identifier`, `voided_at_epoch_ms`,
                   `voided_by_unique_identifier`, `reason`, `records_erased`, `jailings_erased`,
                   `players_released`, `fine_cents_cancelled`, `reviewed_at_epoch_ms`,
                   `reviewed_by_unique_identifier`
            FROM `record_voids`
            ORDER BY `voided_at_epoch_ms` DESC
            """)
    @NotNull List<RecordVoidRow> selectAll();

    /** The charges one void took off, oldest first. */
    @Select("""
            SELECT `change_uuid`, `void_uuid`, `criminal_unique_identifier`, `investigation_unique_identifier`,
                   `changed_at_epoch_ms`, `wanted_points`, `sentence_minutes`, `fine_cents`, `reason`
            FROM `record_void_charges`
            WHERE `void_uuid` = #{id}
            ORDER BY `changed_at_epoch_ms`
            """)
    @NotNull List<RecordVoidChargeRow> selectCharges(@Param("id") @NotNull UUID voidUuid);

    /**
     * Each charge of every void, as the void and whose record it was on. A void's charge count and the
     * players it named both come from these, so the boot reads them in one query. A void with no
     * charges has no row.
     */
    @Select("SELECT `void_uuid`, `criminal_unique_identifier` FROM `record_void_charges`")
    @NotNull List<VoidChargeHolderRow> selectChargeHolders();

    /** Deletes the void, and with it its charges. Returns the rows deleted: one, or none. */
    @Delete("DELETE FROM `record_voids` WHERE `void_uuid` = #{id}")
    int deleteVoid(@Param("id") @NotNull UUID voidUuid);
}
