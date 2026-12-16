package com.minecraftcitiesnetwork.homelandsecurity.economy;

import java.util.logging.Logger;
import org.bukkit.plugin.Plugin;
import io.paradaux.treasury.api.TreasuryApi;
import io.paradaux.treasury.model.economy.Account;
import io.paradaux.treasury.model.economy.TransferRequest;
import com.minecraftcitiesnetwork.homelandsecurity.api.economy.PayoutService;
import com.minecraftcitiesnetwork.homelandsecurity.util.StyledLog;
import org.jetbrains.annotations.NotNull;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

/**
 * Payouts through Treasury.
 * <p>
 * The paying side resolves to the government's GOVERNMENT account and the receiving side to the
 * officer's PERSONAL account, so police pay leaves a treasury and lands in a person's own balance
 * rather than in a business account they happen to own. Realty resolves accounts the same way and
 * for the same reason.
 *
 * <h2>Off the main thread</h2>
 * Treasury performs I/O on every call - account lookups and the transfer itself - so all of it runs
 * on the executor handed in, one the plugin owns and shuts down on disable, and the result comes back
 * as a future. Nothing here touches Bukkit state, so there is nothing that needs the main thread;
 * callers that want to say something to a player schedule that themselves.
 */
public class TreasuryPayoutServiceImp implements PayoutService {

    /** Names this plugin in the ledger entry, so a payout is attributable to the police system. */
    private static final @NotNull String PLUGIN_SYSTEM = "homelandsecurity";

    private final @NotNull Plugin plugin;
    private final @NotNull Logger logger;
    private final @NotNull Executor treasuryWork;

    /**
     * @param plugin       the plugin, for its server and logger
     * @param treasuryWork where Treasury's blocking calls run
     */
    public TreasuryPayoutServiceImp(@NotNull Plugin plugin, @NotNull Logger logger, @NotNull Executor treasuryWork) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.logger = logger;
        this.treasuryWork = Objects.requireNonNull(treasuryWork, "treasuryWork");
    }

    @Override
    public boolean isAvailable() {
        return treasury().isPresent();
    }

    @Override
    public @NotNull CompletableFuture<PayoutResult> pay(
            @NotNull String government,
            @NotNull UUID recipient,
            double amount,
            @NotNull String ledgerMessage) {

        if (Money.isTooLargeToHold(amount)) {
            StyledLog.warn(logger, "Payout", "Refused a payout of " + amount + " to " + recipient
                    + ": no economy holds an amount that large, so check the arrest and solved-case amounts in payouts-config.yml.");
            return CompletableFuture.completedFuture(PayoutResult.REFUSED);
        }
        // Rounded first, as the Vault service does: an amount that rounds to nothing owes nothing.
        double payable = Money.payable(amount);
        if (payable <= 0) {
            return CompletableFuture.completedFuture(PayoutResult.NOTHING_OWED);
        }

        return treasury()
                .map(treasury -> CompletableFuture.supplyAsync(
                        () -> transfer(treasury, government, recipient, payable, ledgerMessage), treasuryWork))
                .orElseGet(() -> CompletableFuture.completedFuture(PayoutResult.UNAVAILABLE));
    }

    @Override
    public @NotNull String format(double amount) {
        return treasury()
                .map(treasury -> treasury.formatAmount(BigDecimal.valueOf(Money.forDisplay(amount))))
                .orElseGet(() -> PayoutAmounts.plain(Money.forDisplay(amount)));
    }

    private @NotNull PayoutResult transfer(
            @NotNull TreasuryApi treasury,
            @NotNull String government,
            @NotNull UUID recipient,
            double amount,
            @NotNull String ledgerMessage) {
        try {
            // The government must already hold an account. Opening one for a payer would invent a
            // treasury out of a misconfigured flag, and the first anyone would know of it is a
            // government paying police out of a balance nobody funded.
            Optional<Account> payerAccount = governmentAccount(treasury, government);
            if (payerAccount.isEmpty()) {
                return PayoutResult.NO_GOVERNMENT;
            }
            Account payer = payerAccount.orElseThrow();

            // Treasury rejects more than two decimal places, and a scaled amount is arithmetic.
            BigDecimal owed = BigDecimal.valueOf(amount).setScale(2, RoundingMode.HALF_UP);

            if (!treasury.hasFunds(payer.getAccountId(), owed)) {
                return PayoutResult.INSUFFICIENT_FUNDS;
            }

            // The recipient is a person being paid, so their personal account is opened if they
            // have none - unlike the payer, there is nothing to get wrong about which one it is.
            Account paid = treasury.resolveOrCreatePersonal(recipient);

            treasury.transfer(new TransferRequest(
                    payer.getAccountId(),
                    paid.getAccountId(),
                    owed,
                    LedgerMessages.fit(ledgerMessage),
                    // Initiator: the police system acted, not a person. The recipient is the
                    // nearest truthful answer to "on whose behalf", and a government whose owner
                    // is not a real account has no UUID to put here at all.
                    recipient,
                    null,
                    PLUGIN_SYSTEM,
                    null
            ));
            return PayoutResult.SUCCESS;
        } catch (Exception refused) {
            StyledLog.warnExpected(logger, "Payout", "Treasury refused a payout of " + amount + " to " + recipient, refused);
            return PayoutResult.REFUSED;
        }
    }

    /**
     * The treasury account a region's flag names, or empty when it names nothing that exists. See
     * {@link TreasuryGovernmentAccounts#find}, which fines resolve through as well.
     */
    private @NotNull Optional<Account> governmentAccount(
            @NotNull TreasuryApi treasury,
            @NotNull String government) {
        return TreasuryGovernmentAccounts.find(treasury, government, logger, "Payout");
    }

    /** Treasury's registered service, or empty when the plugin is absent. */
    private @NotNull Optional<TreasuryApi> treasury() {
        return TreasuryGovernmentAccounts.treasury(plugin);
    }
}
