package net.democracycraft.homelandSecurity.internal.util.database.mapper;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.UUID;

/**
 * Reads and writes {@code fine_debts}.
 */
public interface FineDebtMapper {

    @Select("""
            SELECT debt_uuid, debtor_unique_identifier, government, jail_change_uuid, reason,
                   amount_cents, paid_cents, refunded_cents, levied_at_epoch_ms, settled,
                   settled_at_epoch_ms, attempt_number, pending_attempt_cents
            FROM fine_debts
            WHERE settled = FALSE
            """)
    @NotNull List<FineDebtRow> selectUnsettled();

    @Select("""
            SELECT debt_uuid, debtor_unique_identifier, government, jail_change_uuid, reason,
                   amount_cents, paid_cents, refunded_cents, levied_at_epoch_ms, settled,
                   settled_at_epoch_ms, attempt_number, pending_attempt_cents
            FROM fine_debts
            WHERE jail_change_uuid = #{jailChangeUuid}
            """)
    @NotNull List<FineDebtRow> selectByJailing(@Param("jailChangeUuid") @NotNull UUID jailChangeUuid);

    /** Writes the whole row. A row already stored under its key has every column replaced. */
    @Insert("""
            INSERT INTO fine_debts (debt_uuid, debtor_unique_identifier, government, jail_change_uuid,
                                    reason, amount_cents, paid_cents, refunded_cents,
                                    levied_at_epoch_ms, settled, settled_at_epoch_ms, attempt_number,
                                    pending_attempt_cents)
            VALUES (#{debtUuid}, #{debtorUniqueIdentifier}, #{government}, #{jailChangeUuid},
                    #{reason}, #{amountCents}, #{paidCents}, #{refundedCents},
                    #{leviedAtEpochMs}, #{settled}, #{settledAtEpochMs}, #{attemptNumber},
                    #{pendingAttemptCents})
            ON DUPLICATE KEY UPDATE
                debtor_unique_identifier = VALUES(debtor_unique_identifier),
                government = VALUES(government),
                jail_change_uuid = VALUES(jail_change_uuid),
                reason = VALUES(reason),
                amount_cents = VALUES(amount_cents),
                paid_cents = VALUES(paid_cents),
                refunded_cents = VALUES(refunded_cents),
                levied_at_epoch_ms = VALUES(levied_at_epoch_ms),
                settled = VALUES(settled),
                settled_at_epoch_ms = VALUES(settled_at_epoch_ms),
                attempt_number = VALUES(attempt_number),
                pending_attempt_cents = VALUES(pending_attempt_cents)
            """)
    void upsert(@NotNull FineDebtRow row);
}
