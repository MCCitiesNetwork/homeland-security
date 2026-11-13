package net.democracycraft.homelandSecurity.internal.gameplay.jail;

import net.democracycraft.homelandSecurity.api.util.event.EventPublisher;
import net.democracycraft.homelandSecurity.internal.gameplay.event.BailPaidEvent;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.jail.BailService;
import net.democracycraft.homelandSecurity.api.service.EconomyService;
import net.democracycraft.homelandSecurity.internal.data.config.game.BailConfig;
import net.democracycraft.homelandSecurity.internal.util.Actors;
import net.democracycraft.homelandSecurity.internal.util.StyledLog;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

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

    private static final String BAIL_REASON = "Bail paid";

    private final @NotNull HomelandSecurity plugin;
    private final @NotNull EventPublisher events;

    /** Warns once per server session that money is not actually being taken. */
    private final AtomicBoolean warnedAboutMissingEconomy = new AtomicBoolean();

    public BailServiceImp(@NotNull HomelandSecurity plugin, @NotNull EventPublisher events) {
        this.plugin = plugin;
        this.events = events;
    }

    @Override
    public @NotNull OptionalDouble calculateBail(@NotNull UUID prisonerUniqueIdentifier) {
        BailConfig config = config();
        if (config == null || !config.isOperational()) {
            return OptionalDouble.empty();
        }

        long remainingMs = plugin.getJailingManager()
                .getRemainingSentenceMs(prisonerUniqueIdentifier)
                .orElse(0L);
        if (remainingMs <= 0) {
            return OptionalDouble.empty();
        }

        // Linear in the remaining time, so a sentence under a minute simply pays the fraction of
        // the rate it still owes - no special case needed.
        double minutesRemaining = remainingMs / (double) TimeUnit.MINUTES.toMillis(1);
        double amount = config.getRatePerMinute() * minutesRemaining;

        return OptionalDouble.of(Math.max(amount, config.getMinimumBail()));
    }

    @Override
    public @NotNull CompletableFuture<BailResult> payBail(@NotNull Player payer, @NotNull UUID prisonerUniqueIdentifier) {
        BailConfig config = config();
        if (config == null || !config.isOperational()) {
            return CompletableFuture.completedFuture(BailResult.of(BailResult.Status.DISABLED));
        }

        // Priced again here: the dialog shows the amount it had when it opened, and the sentence
        // keeps running while it is on screen.
        OptionalDouble price = calculateBail(prisonerUniqueIdentifier);
        if (price.isEmpty()) {
            return CompletableFuture.completedFuture(BailResult.of(BailResult.Status.NOT_JAILED));
        }

        double amount = price.getAsDouble();

        return charge(payer, amount)
                .thenApply(charged -> {
                    if (charged != EconomyService.ChargeResult.SUCCESS) {
                        return BailResult.of(switch (charged) {
                            case INSUFFICIENT_FUNDS -> BailResult.Status.INSUFFICIENT_FUNDS;
                            case UNAVAILABLE -> BailResult.Status.PAYMENT_UNAVAILABLE;
                            default -> BailResult.Status.PAYMENT_FAILED;
                        });
                    }

                    // Release on the main thread: the release flow fires PlayerReleasedEvent. Released at
                    // once when the charge finished there, as Vault's does, so the screen that reports
                    // the payment is rebuilt with the prisoner already out and no Pay left on it.
                    Runnable release = () -> {
                        // Read the jail before releasing: the active sentence is gone afterwards.
                        String jailRegion = plugin.getJailingManager().getActiveSentence(prisonerUniqueIdentifier)
                                .map(row -> {
                                    String stored = row.jailRegionIdentifier();
                                    return stored != null ? stored : "unknown";
                                })
                                .orElse("unknown");

                        plugin.getJailingManager()
                                .releaseSentence(prisonerUniqueIdentifier, Actors.identifier(payer), BAIL_REASON)
                                .exceptionally(throwable -> {
                                    StyledLog.error(plugin.getComponentLogger(), "Bail",
                                            "Charged " + payer.getName() + " for the bail of " + prisonerUniqueIdentifier
                                                    + " but the release failed: " + throwable.getMessage());
                                    return null;
                                });

                        plugin.getJailNotificationService().notifyBailPaid(
                                prisonerUniqueIdentifier,
                                payer.getName(),
                                config.formatAmount(amount),
                                jailRegion);
                        events.publish(new BailPaidEvent(
                                prisonerUniqueIdentifier, payer, amount, config.formatAmount(amount), jailRegion));
                    };
                    if (plugin.getServer().isPrimaryThread()) {
                        // The payer is charged by now, so a release that throws is logged, never
                        // reported as a failed payment that invites paying again.
                        try {
                            release.run();
                        } catch (RuntimeException releaseFailure) {
                            StyledLog.error(plugin.getComponentLogger(), "Bail",
                                    "Charged " + payer.getName() + " for the bail of " + prisonerUniqueIdentifier
                                            + " but the release failed: " + releaseFailure.getMessage());
                        }
                    } else {
                        plugin.getServer().getScheduler().runTask(plugin, release);
                    }

                    return BailResult.success(amount);
                })
                .exceptionally(throwable -> {
                    StyledLog.error(plugin.getComponentLogger(), "Bail",
                            "Bail charge failed for " + payer.getName() + ": " + throwable.getMessage());
                    return BailResult.of(BailResult.Status.PAYMENT_FAILED);
                });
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
        EconomyService economyService = plugin.getEconomyService();

        if (!economyService.isAvailable() && warnedAboutMissingEconomy.compareAndSet(false, true)) {
            StyledLog.warn(plugin.getComponentLogger(), "Bail",
                    "A bail was priced but no economy is connected to charge it. Install Vault and an economy "
                            + "plugin, or switch bails off in bail-config.yml, so players are not offered a purchase "
                            + "that always fails.");
        }

        return economyService.charge(payer, amount);
    }

    private @Nullable BailConfig config() {
        try {
            return plugin.getBailConfig();
        } catch (IllegalStateException notLoaded) {
            return null;
        }
    }
}
