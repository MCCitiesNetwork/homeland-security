package com.minecraftcitiesnetwork.homelandsecurity.jail.bail;

import java.util.Optional;
import java.util.logging.Logger;
import com.minecraftcitiesnetwork.homelandsecurity.economy.Money;
import org.bukkit.plugin.Plugin;
import java.util.function.Supplier;
import com.minecraftcitiesnetwork.homelandsecurity.api.notification.JailNotificationService;
import com.minecraftcitiesnetwork.homelandsecurity.api.jail.JailingManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.jail.SentenceSnapshot;
import com.minecraftcitiesnetwork.homelandsecurity.api.util.EventPublisher;
import com.minecraftcitiesnetwork.homelandsecurity.api.jail.BailService;
import com.minecraftcitiesnetwork.homelandsecurity.api.economy.EconomyService;
import com.minecraftcitiesnetwork.homelandsecurity.util.Actors;
import com.minecraftcitiesnetwork.homelandsecurity.util.StyledLog;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.OptionalDouble;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Default {@link BailService}: prices a sentence by the minute and releases through the regular
 * jail release path once the charge goes through.
 */
public class BailServiceImp implements BailService {

    private static final @NotNull String BAIL_REASON = "Bail paid";

    private final @NotNull Plugin plugin;
    private final @NotNull Logger logger;
    private final @NotNull Supplier<JailingManager> jailingManager;
    private final @NotNull Supplier<JailNotificationService> jailNotificationService;
    private final @NotNull Supplier<EconomyService> economyServiceSupplier;
    private final @NotNull Supplier<BailConfig> bailConfig;
    private final @NotNull EventPublisher events;

    /** Warns once per server session that money is not actually being taken. */
    private final @NotNull AtomicBoolean warnedAboutMissingEconomy = new AtomicBoolean();

    /** Each unpayable price is warned of once per server session: a price is asked for on every look at the bail. */
    private final @NotNull AtomicBoolean warnedAboutNoPrice = new AtomicBoolean();
    private final @NotNull AtomicBoolean warnedAboutTooLargePrice = new AtomicBoolean();
    private final @NotNull AtomicBoolean warnedAboutPriceRoundingToNothing = new AtomicBoolean();

    public BailServiceImp(@NotNull Plugin plugin, @NotNull Logger logger, @NotNull Supplier<JailingManager> jailingManager,
            @NotNull Supplier<JailNotificationService> jailNotificationService, @NotNull Supplier<EconomyService> economyServiceSupplier,
            @NotNull Supplier<BailConfig> bailConfig, @NotNull EventPublisher events) {
        this.plugin = plugin;
        this.logger = logger;
        this.jailingManager = jailingManager;
        this.jailNotificationService = jailNotificationService;
        this.economyServiceSupplier = economyServiceSupplier;
        this.bailConfig = bailConfig;
        this.events = events;
    }

    @Override
    public @NotNull OptionalDouble calculateBail(@NotNull UUID prisonerUniqueIdentifier) {
        OptionalDouble raw = rawPrice(prisonerUniqueIdentifier);
        if (raw.isEmpty() || refusesAsUnpayable(raw.getAsDouble())) {
            return OptionalDouble.empty();
        }
        // Rounded here, once: this is the number the dialog shows and the number charged.
        return OptionalDouble.of(Money.payable(raw.getAsDouble()));
    }

    /**
     * The price before it is rounded, with the minimum applied, or empty when bails are off or the
     * prisoner has nothing left to serve.
     */
    private @NotNull OptionalDouble rawPrice(@NotNull UUID prisonerUniqueIdentifier) {
        Optional<BailConfig> loaded = config();
        if (loaded.isEmpty()) {
            return OptionalDouble.empty();
        }
        BailConfig config = loaded.orElseThrow();
        if (!config.isOperational()) {
            return OptionalDouble.empty();
        }

        long remainingMs = jailingManager.get()
                .getRemainingSentenceMs(prisonerUniqueIdentifier)
                .orElse(0L);
        if (remainingMs <= 0) {
            return OptionalDouble.empty();
        }

        // Linear in the remaining time, so a sentence under a minute simply pays the fraction of
        // the rate it still owes - no special case needed.
        double minutesRemaining = remainingMs / (double) TimeUnit.MINUTES.toMillis(1);
        double amount = config.ratePerMinute() * minutesRemaining;
        return OptionalDouble.of(Math.max(amount, config.minimumBail()));
    }

    /**
     * Whether a price is not a number, is more than an economy can hold, or is positive but rounds to
     * nothing. Such a bail is not offered and not charged: rounding it to nothing would release the
     * prisoner for free.
     */
    private boolean refusesAsUnpayable(double rawPrice) {
        if (Double.isNaN(rawPrice)) {
            warnOnce(warnedAboutNoPrice, "A bail priced at " + rawPrice + " is not a number, so bail is not "
                    + "offered. Correct rate-per-minute and minimum-bail in bail-config.yml.");
            return true;
        }
        if (Money.isTooLargeToHold(rawPrice)) {
            warnOnce(warnedAboutTooLargePrice, "A bail priced at " + rawPrice + " is more than an economy can hold, so bail is not "
                    + "offered. Correct rate-per-minute and minimum-bail in bail-config.yml.");
            return true;
        }
        if (rawPrice > 0 && Money.payable(rawPrice) <= 0) {
            warnOnce(warnedAboutPriceRoundingToNothing, "A bail priced at " + rawPrice + " rounds to nothing, so bail is not "
                    + "offered. Raise rate-per-minute and minimum-bail in bail-config.yml.");
            return true;
        }
        return false;
    }

    private void warnOnce(@NotNull AtomicBoolean warned, @NotNull String message) {
        if (warned.compareAndSet(false, true)) {
            StyledLog.warn(logger, "Bail", message);
        }
    }

    @Override
    public @NotNull CompletableFuture<BailResult> payBail(@NotNull Player payer, @NotNull UUID prisonerUniqueIdentifier) {
        Optional<BailConfig> loaded = config();
        if (loaded.isEmpty()) {
            return CompletableFuture.completedFuture(BailResult.of(BailResult.Status.DISABLED));
        }
        BailConfig config = loaded.orElseThrow();
        if (!config.isOperational()) {
            return CompletableFuture.completedFuture(BailResult.of(BailResult.Status.DISABLED));
        }

        // Priced again here: the dialog shows the amount it had when it opened, and the sentence
        // keeps running while it is on screen.
        OptionalDouble raw = rawPrice(prisonerUniqueIdentifier);
        if (raw.isEmpty()) {
            return CompletableFuture.completedFuture(BailResult.of(BailResult.Status.NOT_JAILED));
        }
        if (refusesAsUnpayable(raw.getAsDouble())) {
            return CompletableFuture.completedFuture(BailResult.of(BailResult.Status.DISABLED));
        }

        double amount = Money.payable(raw.getAsDouble());

        return charge(payer, amount)
                .thenApply(charged -> {
                    if (charged != EconomyService.ChargeResult.SUCCESS) {
                        // The refusal carries the price that was asked, so the screen names it.
                        return new BailResult(refusalOf(charged), amount);
                    }
                    releaseOnMainThread(payer, prisonerUniqueIdentifier, amount);
                    return BailResult.success(amount);
                })
                .exceptionally(throwable -> {
                    StyledLog.error(logger, "Bail", "Bail charge failed for " + payer.getName(), throwable);
                    return BailResult.of(BailResult.Status.PAYMENT_FAILED);
                });
    }

    private static @NotNull BailResult.Status refusalOf(@NotNull EconomyService.ChargeResult charged) {
        return switch (charged) {
            case INSUFFICIENT_FUNDS -> BailResult.Status.INSUFFICIENT_FUNDS;
            case UNAVAILABLE -> BailResult.Status.PAYMENT_UNAVAILABLE;
            default -> BailResult.Status.PAYMENT_FAILED;
        };
    }

    /**
     * Releases the prisoner on the main thread: the release flow fires PlayerReleasedEvent. Released at
     * once when the charge finished there, as Vault's does, so the screen that reports the payment is
     * rebuilt with the prisoner already out and no Pay left on it.
     */
    private void releaseOnMainThread(@NotNull Player payer, @NotNull UUID prisonerUniqueIdentifier, double amount) {
        if (plugin.getServer().isPrimaryThread()) {
            // The payer is charged by now, so a release that throws is logged, never
            // reported as a failed payment that invites paying again.
            try {
                release(payer, prisonerUniqueIdentifier, amount);
            } catch (RuntimeException releaseFailure) {
                StyledLog.error(logger, "Bail", "Charged " + payer.getName() + " for the bail of " + prisonerUniqueIdentifier
                                + " but the release failed", releaseFailure);
            }
        } else {
            plugin.getServer().getScheduler().runTask(plugin, () -> release(payer, prisonerUniqueIdentifier, amount));
        }
    }

    private void release(@NotNull Player payer, @NotNull UUID prisonerUniqueIdentifier, double amount) {
        String shown = economyServiceSupplier.get().format(amount);
        // Read the jail before releasing: the active sentence is gone afterwards.
        String jailRegion = jailingManager.get().getActiveSentence(prisonerUniqueIdentifier)
                .flatMap(SentenceSnapshot::jailRegionIdentifier)
                .orElse("unknown");

        jailingManager.get()
                .releaseSentence(prisonerUniqueIdentifier, Actors.identifier(payer), BAIL_REASON)
                .exceptionally(throwable -> {
                    StyledLog.error(logger, "Bail", "Charged " + payer.getName() + " for the bail of " + prisonerUniqueIdentifier
                                    + " but the release failed", throwable);
                    return null;
                });

        jailNotificationService.get().notifyBailPaid(
                prisonerUniqueIdentifier,
                payer.getName(),
                shown,
                jailRegion);
        events.publish(new BailPaidEvent(
                prisonerUniqueIdentifier, payer, amount, shown, jailRegion));
    }

    /**
     * Takes the money for a bail, through the server economy.
     * <p>
     * The single seam between bails and the economy: anything but
     * {@link EconomyService.ChargeResult#SUCCESS} leaves the prisoner in jail, so a server whose
     * economy is missing or refuses the charge cannot release anybody for free.
     *
     * @param payer  the player being charged
     * @param amount the amount to take
     * @return a future resolving to the outcome of the transaction
     */
    protected @NotNull CompletableFuture<EconomyService.ChargeResult> charge(@NotNull Player payer, double amount) {
        EconomyService economyService = economyServiceSupplier.get();

        if (!economyService.isAvailable() && warnedAboutMissingEconomy.compareAndSet(false, true)) {
            StyledLog.warn(logger, "Bail",
                    "A bail was priced but no economy is connected to charge it. Install Vault and an economy "
                            + "plugin, or switch bails off in bail-config.yml, so players are not offered a purchase "
                            + "that always fails.");
        }

        return economyService.charge(payer, amount);
    }

    private @NotNull Optional<BailConfig> config() {
        try {
            return Optional.of(bailConfig.get());
        } catch (IllegalStateException notLoaded) {
            return Optional.empty();
        }
    }
}
