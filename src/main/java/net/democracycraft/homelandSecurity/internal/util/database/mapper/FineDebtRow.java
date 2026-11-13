package net.democracycraft.homelandSecurity.internal.util.database.mapper;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * One row of {@code fine_debts}: a fine levied at a jailing, and how much of it has been paid.
 * <p>
 * Money is in whole cents throughout: a {@code DOUBLE} cannot hold most two-decimal amounts, and a
 * debt paid off in many small collections would drift. A debt stays in the table once settled, as
 * the record of what was fined and paid.
 *
 * @param government          who the fine is owed to, exactly as the jail region's
 *                            government-account flag names it: a Treasury account id, or the UUID
 *                            owning a government account
 * @param jailChangeUuid      the JAIL or RECAPTURE history entry that levied this fine, or null
 *                            when it names none
 * @param amountCents         what is owed in total. Lowered when a case the fine answered for is
 *                            erased
 * @param refundedCents       paid back to the debtor after a case the fine answered for was erased
 * @param settled             only the index unsettled debts are loaded by; the settled time decides
 * @param attemptNumber       how many collections have been tried. Part of each one's
 *                            duplicate-prevention key
 * @param pendingAttemptCents the amount of a collection sent to Treasury and not yet confirmed.
 *                            Only a crash between the two leaves it set, and it is then retried
 *                            with this amount and the same key, never a new one
 */
public record FineDebtRow(
        @NotNull UUID debtUuid,
        @NotNull UUID debtorUniqueIdentifier,
        @NotNull String government,
        @Nullable UUID jailChangeUuid,
        @Nullable String reason,
        long amountCents,
        long paidCents,
        long refundedCents,
        long leviedAtEpochMs,
        boolean settled,
        @Nullable Long settledAtEpochMs,
        int attemptNumber,
        @Nullable Long pendingAttemptCents
) {
}
