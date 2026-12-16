package com.minecraftcitiesnetwork.homelandsecurity.economy;

import java.util.logging.Logger;
import org.bukkit.plugin.Plugin;
import com.minecraftcitiesnetwork.homelandsecurity.api.economy.EconomyService;
import com.minecraftcitiesnetwork.homelandsecurity.util.StyledLog;
import net.milkbowl.vault.economy.Economy;
import net.milkbowl.vault.economy.EconomyResponse;
import org.bukkit.OfflinePlayer;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;

/**
 * {@link EconomyService} backed by Vault.
 * <p>
 * Vault itself holds no money: an economy plugin registers a provider with it, and does so on its
 * own schedule, which may be after this plugin has finished enabling. The provider is therefore
 * resolved lazily on every charge and only cached once found, so a late-registering economy still
 * works without a reload.
 * <p>
 * This class must only be constructed when Vault is actually installed - it is what keeps the
 * {@code net.milkbowl.vault} classes off the class path of servers running without it.
 */
public class VaultEconomyServiceImp implements EconomyService {

    private final @NotNull Plugin plugin;
    private final @NotNull Logger logger;

    /** Cached provider. Volatile because charges can be requested from any thread. */
    private volatile @Nullable Economy economy;

    /** Keeps the missing-economy complaint to once per server session. */
    private final @NotNull AtomicBoolean warnedAboutMissingProvider = new AtomicBoolean();

    public VaultEconomyServiceImp(@NotNull Plugin plugin, @NotNull Logger logger) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.logger = logger;
    }

    @Override
    public boolean isAvailable() {
        return resolveEconomy().isPresent();
    }

    @Override
    public @NotNull String format(double amount) {
        return resolveEconomy()
                .map(resolved -> resolved.format(Money.forDisplay(amount)))
                .orElseGet(() -> PayoutAmounts.plain(Money.forDisplay(amount)));
    }

    @Override
    public @NotNull CompletableFuture<ChargeResult> charge(@NotNull OfflinePlayer payer, double amount) {
        Objects.requireNonNull(payer, "payer");

        // Vault's economies take two decimal places, and differ in what they do with more.
        if (Money.isTooLargeToHold(amount)) {
            StyledLog.warn(logger, "Economy", "Refused a charge of " + amount + " from " + payer.getName()
                    + ": no economy holds an amount that large, so check the price in the config file that set it.");
            return CompletableFuture.completedFuture(ChargeResult.REFUSED);
        }
        double payable = Money.payable(amount);
        if (payable <= 0) {
            return CompletableFuture.completedFuture(ChargeResult.SUCCESS);
        }

        // Economy plugins are generally not thread safe, so the transaction itself always runs on
        // the main thread even though the caller may be anywhere.
        return resolveEconomy()
                .map(resolved -> onMainThread(() -> withdraw(resolved, payer, payable)))
                .orElseGet(() -> {
                    if (warnedAboutMissingProvider.compareAndSet(false, true)) {
                        StyledLog.warn(logger, "Economy",
                                "Vault is installed but no economy plugin has registered with it. Charges are being refused, "
                                        + "so anything that costs money cannot be bought until an economy is connected.");
                    }
                    return CompletableFuture.completedFuture(ChargeResult.UNAVAILABLE);
                });
    }

    /**
     * Performs the withdrawal. Always called on the main thread.
     */
    private @NotNull ChargeResult withdraw(@NotNull Economy economy, @NotNull OfflinePlayer payer, double amount) {
        try {
            // An account that does not exist holds nothing, so any positive charge is unaffordable.
            // Checked before has(), which some economies do not tolerate for unknown accounts.
            if (!economy.hasAccount(payer) || !economy.has(payer, amount)) {
                return ChargeResult.INSUFFICIENT_FUNDS;
            }

            EconomyResponse response = economy.withdrawPlayer(payer, amount);
            if (response == null) {
                StyledLog.warn(logger, "Economy",
                        "Economy " + economy.getName() + " returned no response withdrawing " + amount
                                + " from " + payer.getName() + "; treating the charge as refused.");
                return ChargeResult.REFUSED;
            }

            if (response.transactionSuccess()) {
                return ChargeResult.SUCCESS;
            }

            StyledLog.warn(logger, "Economy",
                    "Economy " + economy.getName() + " refused a withdrawal of " + amount + " from "
                            + payer.getName() + ": " + response.errorMessage);
            return ChargeResult.REFUSED;
        } catch (RuntimeException failure) {
            // A misbehaving economy must not take the caller down with it: the charge is refused,
            // which for every caller means the purchase simply does not happen.
            StyledLog.error(logger, "Economy",
                    "Economy threw while withdrawing " + amount + " from " + payer.getName(), failure);
            return ChargeResult.REFUSED;
        }
    }

    /**
     * Runs work on the main thread, inline when already there so a charge issued from a click is
     * not delayed by a tick.
     */
    private @NotNull CompletableFuture<ChargeResult> onMainThread(@NotNull Supplier<ChargeResult> work) {
        if (plugin.getServer().isPrimaryThread()) {
            return CompletableFuture.completedFuture(work.get());
        }

        // The scheduler rejects tasks once the plugin is disabling, and money must not be taken
        // during a shutdown that cannot finish the transaction anyway.
        if (!plugin.isEnabled()) {
            return CompletableFuture.completedFuture(ChargeResult.UNAVAILABLE);
        }

        CompletableFuture<ChargeResult> future = new CompletableFuture<>();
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

        if (resolved != null && cached == null) {
            StyledLog.info(logger, "Economy",
                    "Connected to economy " + resolved.getName() + " through Vault.");
        }

        economy = resolved;
        return Optional.ofNullable(resolved);
    }
}
