package net.democracycraft.homelandSecurity.internal.util.database.entity.tables;

import net.democracycraft.democracyLib.api.database.annotations.Column;
import net.democracycraft.democracyLib.api.database.annotations.Index;
import net.democracycraft.democracyLib.api.database.annotations.PrimaryKey;
import net.democracycraft.democracyLib.api.database.annotations.SqlType;
import net.democracycraft.democracyLib.api.database.annotations.Table;

import java.util.UUID;

/**
 * One fine levied at a jailing, and how much of it has been paid.
 * <p>
 * Money is in whole cents throughout: a {@code DOUBLE} cannot hold most two-decimal amounts, and a
 * debt paid off in many small collections would drift. A debt stays in the table once settled, as
 * the record of what was fined and paid.
 */
@Table("fine_debts")
public interface FineDebtDao {

    @Column(name = "debt_uuid", nullable = false, type = SqlType.VARCHAR, length = 36)
    @PrimaryKey
    UUID getDebtUuid();

    @Column(name = "debtor_unique_identifier", nullable = false, type = SqlType.VARCHAR, length = 36)
    @Index
    UUID getDebtorUniqueIdentifier();

    /**
     * Who the fine is owed to, exactly as the jail region's government-account flag names it: a
     * Treasury account id, or the UUID owning a government account.
     */
    @Column(name = "government", nullable = false, type = SqlType.VARCHAR, length = 64)
    String getGovernment();

    /** The JAIL or RECAPTURE history entry that levied this fine, or null when it names none. */
    @Column(name = "jail_change_uuid", nullable = true, type = SqlType.VARCHAR, length = 36)
    @Index
    UUID getJailChangeUuid();

    @Column(name = "reason", nullable = true, type = SqlType.TEXT)
    String getReason();

    /** What is owed in total. Lowered when a case the fine answered for is erased. */
    @Column(name = "amount_cents", nullable = false, type = SqlType.BIGINT)
    long getAmountCents();

    @Column(name = "paid_cents", nullable = false, type = SqlType.BIGINT)
    long getPaidCents();

    /** Paid back to the debtor after a case the fine answered for was erased. */
    @Column(name = "refunded_cents", nullable = false, type = SqlType.BIGINT)
    long getRefundedCents();

    @Column(name = "levied_at_epoch_ms", nullable = false, type = SqlType.BIGINT)
    long getLeviedAtEpochMs();

    @Column(name = "settled", nullable = false, type = SqlType.BOOLEAN)
    @Index
    boolean isSettled();

    @Column(name = "settled_at_epoch_ms", nullable = true, type = SqlType.BIGINT)
    Long getSettledAtEpochMs();

    /** How many collections have been tried. Part of each one's duplicate-prevention key. */
    @Column(name = "attempt_number", nullable = false, type = SqlType.INT)
    int getAttemptNumber();

    /**
     * The amount of a collection sent to Treasury and not yet confirmed. Only a crash between the
     * two leaves it set, and it is then retried with this amount and the same key, never a new one.
     */
    @Column(name = "pending_attempt_cents", nullable = true, type = SqlType.BIGINT)
    Long getPendingAttemptCents();
}
