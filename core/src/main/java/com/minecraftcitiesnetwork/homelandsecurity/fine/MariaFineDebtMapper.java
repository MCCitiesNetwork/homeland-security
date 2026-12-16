package com.minecraftcitiesnetwork.homelandsecurity.fine;

import java.util.List;
import java.util.UUID;
import org.apache.ibatis.annotations.Arg;
import org.apache.ibatis.annotations.ConstructorArgs;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.jetbrains.annotations.NotNull;

/**
 * {@link FineDebtMapper} for MariaDB and MySQL.
 */
public interface MariaFineDebtMapper extends FineDebtMapper {

    @Override
    @Select("""
            SELECT debtUuid, debtorUniqueIdentifier, government, jailChangeUuid, reason,
                   amountCents, paidCents, refundedCents, leviedAtEpochMs, settled,
                   settledAtEpochMs, attemptNumber, pendingAttemptCents
            FROM FineDebt
            WHERE settled = FALSE
            """)
    @ConstructorArgs({
            @Arg(column = "debtUuid", javaType = UUID.class),
            @Arg(column = "debtorUniqueIdentifier", javaType = UUID.class),
            @Arg(column = "government", javaType = String.class),
            @Arg(column = "jailChangeUuid", javaType = UUID.class),
            @Arg(column = "reason", javaType = String.class),
            @Arg(column = "amountCents", javaType = long.class),
            @Arg(column = "paidCents", javaType = long.class),
            @Arg(column = "refundedCents", javaType = long.class),
            @Arg(column = "leviedAtEpochMs", javaType = long.class),
            @Arg(column = "settled", javaType = boolean.class),
            @Arg(column = "settledAtEpochMs", javaType = Long.class),
            @Arg(column = "attemptNumber", javaType = int.class),
            @Arg(column = "pendingAttemptCents", javaType = Long.class)
    })
    @NotNull List<FineDebtEntity> selectUnsettled();

    @Override
    @Select("""
            SELECT debtUuid, debtorUniqueIdentifier, government, jailChangeUuid, reason,
                   amountCents, paidCents, refundedCents, leviedAtEpochMs, settled,
                   settledAtEpochMs, attemptNumber, pendingAttemptCents
            FROM FineDebt
            WHERE jailChangeUuid = #{jailChangeUuid}
            """)
    @ConstructorArgs({
            @Arg(column = "debtUuid", javaType = UUID.class),
            @Arg(column = "debtorUniqueIdentifier", javaType = UUID.class),
            @Arg(column = "government", javaType = String.class),
            @Arg(column = "jailChangeUuid", javaType = UUID.class),
            @Arg(column = "reason", javaType = String.class),
            @Arg(column = "amountCents", javaType = long.class),
            @Arg(column = "paidCents", javaType = long.class),
            @Arg(column = "refundedCents", javaType = long.class),
            @Arg(column = "leviedAtEpochMs", javaType = long.class),
            @Arg(column = "settled", javaType = boolean.class),
            @Arg(column = "settledAtEpochMs", javaType = Long.class),
            @Arg(column = "attemptNumber", javaType = int.class),
            @Arg(column = "pendingAttemptCents", javaType = Long.class)
    })
    @NotNull List<FineDebtEntity> selectByJailing(@Param("jailChangeUuid") @NotNull UUID jailChangeUuid);

    @Override
    @Insert("""
            INSERT INTO FineDebt (debtUuid, debtorUniqueIdentifier, government, jailChangeUuid,
                                    reason, amountCents, paidCents, refundedCents,
                                    leviedAtEpochMs, settled, settledAtEpochMs, attemptNumber,
                                    pendingAttemptCents)
            VALUES (#{entity.debtUuid}, #{entity.debtorUniqueIdentifier}, #{entity.government}, #{entity.jailChangeUuid},
                    #{entity.reason}, #{entity.amountCents}, #{entity.paidCents}, #{entity.refundedCents},
                    #{entity.leviedAtEpochMs}, #{entity.settled}, #{entity.settledAtEpochMs}, #{entity.attemptNumber},
                    #{entity.pendingAttemptCents})
            ON DUPLICATE KEY UPDATE
                debtorUniqueIdentifier = VALUES(debtorUniqueIdentifier),
                government = VALUES(government),
                jailChangeUuid = VALUES(jailChangeUuid),
                reason = VALUES(reason),
                amountCents = VALUES(amountCents),
                paidCents = VALUES(paidCents),
                refundedCents = VALUES(refundedCents),
                leviedAtEpochMs = VALUES(leviedAtEpochMs),
                settled = VALUES(settled),
                settledAtEpochMs = VALUES(settledAtEpochMs),
                attemptNumber = VALUES(attemptNumber),
                pendingAttemptCents = VALUES(pendingAttemptCents)
            """)
    void upsert(@Param("entity") @NotNull FineDebtEntity entity);
}
