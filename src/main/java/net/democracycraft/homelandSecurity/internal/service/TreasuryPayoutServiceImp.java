package net.democracycraft.homelandSecurity.internal.service;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.treasury.api.TreasuryApi;
import net.democracycraft.treasury.model.economy.Account;
import net.democracycraft.treasury.model.economy.AccountType;
import net.democracycraft.treasury.model.economy.TransferRequest;
import net.democracycraft.homelandSecurity.api.service.PayoutService;
import net.democracycraft.homelandSecurity.internal.util.StyledLog;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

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
 * on the common pool and the result comes back as a future. Nothing here touches Bukkit state, so
 * there is nothing that needs the main thread; callers that want to say something to a player
 * schedule that themselves.
 */
public class TreasuryPayoutServiceImp implements PayoutService {

    /** Names this plugin in the ledger entry, so a payout is attributable to the police system. */
    private static final String PLUGIN_SYSTEM = "homelandsecurity";

    private final @NotNull HomelandSecurity plugin;

    public TreasuryPayoutServiceImp(@NotNull HomelandSecurity plugin) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
    }

    @Override
    public boolean isAvailable() {
        return treasury() != null;
    }

    @Override
    public @NotNull CompletableFuture<PayoutResult> pay(
            @NotNull String government,
            @NotNull UUID recipient,
            double amount,
            @NotNull String ledgerMessage) {

        if (amount <= 0) {
            return CompletableFuture.completedFuture(PayoutResult.NOTHING_OWED);
        }

        TreasuryApi treasury = treasury();
        if (treasury == null) {
            return CompletableFuture.completedFuture(PayoutResult.UNAVAILABLE);
        }

        return CompletableFuture.supplyAsync(() -> transfer(treasury, government, recipient, amount, ledgerMessage));
    }

    @Override
    public @NotNull String format(double amount) {
        TreasuryApi treasury = treasury();
        if (treasury == null) {
            return PayoutAmounts.plain(amount);
        }
        String formatted = treasury.formatAmount(BigDecimal.valueOf(amount));

        return formatted == null ? PayoutAmounts.plain(amount) : formatted;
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
            Account payer = governmentAccount(treasury, government);
            if (payer == null) {
                return PayoutResult.NO_GOVERNMENT;
            }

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
                    ledgerMessage,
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
            StyledLog.warn(plugin.getComponentLogger(), "Payout",
                    "Treasury refused a payout of " + amount + " to " + recipient + ": " + refused.getMessage());
            return PayoutResult.REFUSED;
        }
    }

    /**
     * The treasury account a region's flag names, or null when it names nothing that exists.
     *
     * <h2>Two ways to name a government, because there are two kinds</h2>
     * A whole number is an account id, taken straight to the account. This is the form to use for a
     * government that is not a player: its account exists without any real owner behind it, so
     * there is no owner UUID to look it up by.
     * <p>
     * A UUID is instead the <em>owner</em> of a government account, for the legacy entities that
     * are real accounts owning both a personal and a government balance. Those resolve
     * GOVERNMENT-only and never fall back to personal, so police pay leaves the treasury rather
     * than the balance of whoever holds the office.
     */
    private @Nullable Account governmentAccount(
            @NotNull TreasuryApi treasury,
            @NotNull String government) {
        try {
            return treasury.getAccountById(Integer.parseInt(government));
        } catch (NumberFormatException notAnAccountId) {
            // Not an id, so it should be an owner UUID.
        }

        UUID owner;
        try {
            owner = UUID.fromString(government);
        } catch (IllegalArgumentException notAUuid) {
            StyledLog.warn(plugin.getComponentLogger(), "Payout",
                    "A region names its paying government as '" + government + "', which is neither a "
                            + "Treasury account id nor a UUID. Nobody is paid for work there until it is fixed.");
            return null;
        }

        List<Account> accounts = treasury.getAccountsByTypeAndOwner(AccountType.GOVERNMENT, owner);

        return accounts == null ? null : accounts.stream().findFirst().orElse(null);
    }

    /**
     * Treasury's registered service, or null when the plugin is absent.
     * <p>
     * Looked up per call rather than cached at boot: Treasury registers while the server is still
     * enabling, and a service resolved once at startup would be null for the rest of the session.
     * This class is only ever constructed when Treasury is enabled, which is what lets it import
     * Treasury types directly instead of naming them inline.
     */
    private @Nullable TreasuryApi treasury() {
        if (!plugin.getServer().getPluginManager().isPluginEnabled("Treasury")) {
            return null;
        }
        return Optional.ofNullable(plugin.getServer().getServicesManager()
                        .getRegistration(TreasuryApi.class))
                .map(RegisteredServiceProvider::getProvider)
                .orElse(null);
    }
}
