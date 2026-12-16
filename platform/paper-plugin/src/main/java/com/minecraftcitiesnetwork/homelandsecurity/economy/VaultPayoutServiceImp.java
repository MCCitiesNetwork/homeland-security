package com.minecraftcitiesnetwork.homelandsecurity.economy;

import java.util.logging.Logger;
import org.bukkit.plugin.Plugin;
import com.minecraftcitiesnetwork.homelandsecurity.api.economy.PayoutService;
import com.minecraftcitiesnetwork.homelandsecurity.util.StyledLog;
import net.milkbowl.vault.economy.Economy;
import net.milkbowl.vault.economy.EconomyResponse;
import org.bukkit.OfflinePlayer;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;

/**
 * {@link PayoutService} backed by Vault, for servers without Treasury.
 *
 * <h2>What is lost without Treasury</h2>
 * Vault has no account types and no transaction history, so the government is whatever balance its
 * UUID owns as an ordinary player, and the ledger message is discarded. The money still moves and
 * the same balance is still drawn down - what goes is the record of why, which is the reason
 * Treasury is preferred when both are installed.
 * <p>
 * It also means a government that is not an account at all cannot pay here. Treasury can hold a
 * government account with no real owner behind it and a region may name it by account id; Vault has
 * no such notion, so those regions pay nobody until Treasury is installed.
 *
 * <h2>Two steps that have to look like one</h2>
 * A transfer here is a withdrawal followed by a deposit, and the deposit can fail on its own. When
 * it does the withdrawal is put back, so a failed payout never leaves a government poorer with
 * nobody paid. Both steps run on the main thread, together, because economy plugins are generally
 * not thread safe and a half-applied transfer must not interleave with another.
 * <p>
 * This class must only be constructed when Vault is installed - it is what keeps the
 * {@code net.milkbowl.vault} classes off the class path of servers running without it.
 */
public class VaultPayoutServiceImp implements PayoutService {

    private final @NotNull Plugin plugin;
    private final @NotNull Logger logger;

    /** Cached provider. Volatile because payouts can be requested from any thread. */
    private volatile @Nullable Economy economy;

    /** Keeps the missing-economy complaint to once per server session. */
    private final @NotNull AtomicBoolean warnedAboutMissingProvider = new AtomicBoolean();

    /** Same, for a government Vault cannot possibly pay from. */
    private final @NotNull AtomicBoolean warnedAboutNonPlayerGovernment = new AtomicBoolean();

    public VaultPayoutServiceImp(@NotNull Plugin plugin, @NotNull Logger logger) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.logger = logger;
    }

    @Override
    public boolean isAvailable() {
        return resolveEconomy().isPresent();
    }

    @Override
    public @NotNull CompletableFuture<PayoutResult> pay(
            @NotNull String government,
            @NotNull UUID recipient,
            double amount,
            @NotNull String ledgerMessage) {

        // Vault's economies take two decimal places, and differ in what they do with more.
        if (Money.isTooLargeToHold(amount)) {
            StyledLog.warn(logger, "Payout", "Refused a payout of " + amount + " to " + recipient
                    + ": no economy holds an amount that large, so check the arrest and solved-case amounts in payouts-config.yml.");
            return CompletableFuture.completedFuture(PayoutResult.REFUSED);
        }
        double payable = Money.payable(amount);
        if (payable <= 0) {
            return CompletableFuture.completedFuture(PayoutResult.NOTHING_OWED);
        }

        return resolveEconomy()
                .map(resolved -> payFrom(resolved, government, recipient, payable))
                .orElseGet(() -> {
                    if (warnedAboutMissingProvider.compareAndSet(false, true)) {
                        StyledLog.warn(logger, "Payout",
                                "Vault is installed but no economy plugin has registered with it, so police work cannot be paid for.");
                    }
                    return CompletableFuture.completedFuture(PayoutResult.UNAVAILABLE);
                });
    }

    private @NotNull CompletableFuture<PayoutResult> payFrom(
            @NotNull Economy resolved,
            @NotNull String government,
            @NotNull UUID recipient,
            double payable) {
        // Vault only knows balances belonging to accounts, so a government has to be one. An
        // account id means nothing here - that is a Treasury concept - and a government that is not
        // a real account has no balance for Vault to draw down at all.
        UUID owner;
        try {
            owner = UUID.fromString(government);
        } catch (IllegalArgumentException notAUuid) {
            if (warnedAboutNonPlayerGovernment.compareAndSet(false, true)) {
                StyledLog.warn(logger, "Payout",
                        "A region names its paying government as '" + government + "'. Without Treasury a "
                                + "government has to be an account UUID with a balance, so nobody is paid for "
                                + "work there. Install Treasury, or name a government that owns a Vault balance.");
            }
            return CompletableFuture.completedFuture(PayoutResult.NO_GOVERNMENT);
        }

        OfflinePlayer payer = plugin.getServer().getOfflinePlayer(owner);
        OfflinePlayer paid = plugin.getServer().getOfflinePlayer(recipient);

        return onMainThread(() -> transfer(resolved, payer, paid, payable));
    }

    @Override
    public @NotNull String format(double amount) {
        return resolveEconomy()
                .map(resolved -> resolved.format(Money.forDisplay(amount)))
                .orElseGet(() -> PayoutAmounts.plain(Money.forDisplay(amount)));
    }

    /**
     * Moves the money. Always called on the main thread.
     */
    private @NotNull PayoutResult transfer(
            @NotNull Economy economy,
            @NotNull OfflinePlayer payer,
            @NotNull OfflinePlayer recipient,
            double amount) {
        try {
            // No account means no treasury to pay from. Reported as NO_GOVERNMENT rather than as
            // insufficient funds, because the two want different fixes: one is a misconfigured
            // flag, the other a government that needs topping up.
            if (!economy.hasAccount(payer)) {
                return PayoutResult.NO_GOVERNMENT;
            }
            if (!economy.has(payer, amount)) {
                return PayoutResult.INSUFFICIENT_FUNDS;
            }

            EconomyResponse withdrawal = economy.withdrawPlayer(payer, amount);
            if (withdrawal == null || !withdrawal.transactionSuccess()) {
                StyledLog.warn(logger, "Payout",
                        "Economy " + economy.getName() + " refused to withdraw " + amount
                                + " from the paying government: "
                                + (withdrawal == null ? "no response" : withdrawal.errorMessage));
                return PayoutResult.REFUSED;
            }

            EconomyResponse deposit = economy.depositPlayer(recipient, amount);
            if (deposit == null || !deposit.transactionSuccess()) {
                // Put it back. A government that paid for nothing is worse than a payout that
                // simply did not happen, and this is the only moment anything knows to undo it.
                EconomyResponse refund = economy.depositPlayer(payer, amount);
                if (refund == null || !refund.transactionSuccess()) {
                    StyledLog.error(logger, "Payout",
                            "Economy " + economy.getName() + " took " + amount
                                    + " from the paying government, could not pay it out, and could not "
                                    + "give it back. That amount is missing and needs restoring by hand.");
                } else {
                    StyledLog.warn(logger, "Payout",
                            "Economy " + economy.getName() + " refused to pay " + amount
                                    + " to " + recipient.getName() + "; the government was refunded.");
                }
                return PayoutResult.REFUSED;
            }

            return PayoutResult.SUCCESS;
        } catch (RuntimeException failure) {
            StyledLog.error(logger, "Payout",
                    "Economy threw while paying " + amount + " to " + recipient.getName(), failure);
            return PayoutResult.REFUSED;
        }
    }

    /**
     * Runs work on the main thread, inline when already there.
     */
    private @NotNull CompletableFuture<PayoutResult> onMainThread(@NotNull Supplier<PayoutResult> work) {
        if (plugin.getServer().isPrimaryThread()) {
            return CompletableFuture.completedFuture(work.get());
        }

        // The scheduler rejects tasks once the plugin is disabling, and a transfer must not start
        // during a shutdown that cannot finish its second half.
        if (!plugin.isEnabled()) {
            return CompletableFuture.completedFuture(PayoutResult.UNAVAILABLE);
        }

        CompletableFuture<PayoutResult> future = new CompletableFuture<>();
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            try {
                future.complete(work.get());
            } catch (RuntimeException failure) {
                future.completeExceptionally(failure);
            }
        });
        return future;
    }

    /**
     * Gets the registered economy, re-asking Vault whenever the cached one is missing or has been
     * switched off.
     */
    private @NotNull Optional<Economy> resolveEconomy() {
        Economy cached = economy;
        if (cached != null && cached.isEnabled()) {
            return Optional.of(cached);
        }

        RegisteredServiceProvider<Economy> registration =
                plugin.getServer().getServicesManager().getRegistration(Economy.class);
        Economy resolved = registration == null ? null : registration.getProvider();

        economy = resolved;
        return Optional.ofNullable(resolved);
    }
}
