package com.minecraftcitiesnetwork.homelandsecurity.economy;

import java.util.logging.Logger;
import com.minecraftcitiesnetwork.homelandsecurity.api.notification.NotificationService;
import org.bukkit.plugin.Plugin;
import java.util.function.Supplier;
import com.minecraftcitiesnetwork.homelandsecurity.api.util.EventPublisher;
import com.minecraftcitiesnetwork.homelandsecurity.api.region.Region;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.Investigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.economy.PayoutService;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.CaseReference;
import com.minecraftcitiesnetwork.homelandsecurity.api.profile.PlayerNames;
import com.minecraftcitiesnetwork.homelandsecurity.api.role.police.PoliceRole;
import com.minecraftcitiesnetwork.homelandsecurity.notification.PayoutNotificationSettings;
import net.kyori.adventure.text.Component;
import com.minecraftcitiesnetwork.homelandsecurity.util.StyledLog;
import org.bukkit.Location;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Turns a piece of police work into a payout.
 * <p>
 * One place decides all of it: whether payouts are on, who funds this particular piece of work,
 * what it is worth, and what the government's ledger will say about it. The call sites - an arrest
 * completing, a case closing - only report that the work happened.
 *
 * <h2>Nothing here is allowed to matter</h2>
 * Every method returns void and swallows its own failures into the log. An arrest that cannot be
 * paid for is still an arrest, and a case nobody funds is still solved; a payout is bookkeeping
 * about work already done, so no caller waits on it and no caller can be broken by it.
 */
public final class PolicePayouts {

    private final @NotNull Plugin plugin;
    private final @NotNull Logger logger;
    private final @NotNull Supplier<PayingGovernment> payingGovernment;
    private final @NotNull Supplier<PayoutService> payoutService;
    private final @NotNull Supplier<NotificationService> payoutNotificationService;
    private final @NotNull Supplier<PayoutNotificationSettings> payoutNotificationConfig;
    private final @NotNull Supplier<PayoutsSettings> payoutsConfig;
    private final @NotNull EventPublisher events;

    public PolicePayouts(@NotNull Plugin plugin, @NotNull Logger logger, @NotNull Supplier<PayingGovernment> payingGovernment,
            @NotNull Supplier<PayoutService> payoutService,
            @NotNull Supplier<NotificationService> payoutNotificationService, @NotNull Supplier<PayoutNotificationSettings> payoutNotificationConfig,
            @NotNull Supplier<PayoutsSettings> payoutsConfig, @NotNull EventPublisher events) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.logger = logger;
        this.payingGovernment = payingGovernment;
        this.payoutService = payoutService;
        this.payoutNotificationService = payoutNotificationService;
        this.payoutNotificationConfig = payoutNotificationConfig;
        this.payoutsConfig = payoutsConfig;
        this.events = Objects.requireNonNull(events, "events");
    }

    /**
     * Pays the officer who brought a prisoner in.
     * <p>
     * Funded by the jurisdiction of the jail the prisoner was taken to, not of wherever the arrest
     * physically happened: the jail is the police facility that booked them, and it is the thing
     * with a government behind it. A jail that names none falls back to the configured default
     * arrest government, and pays nobody when that is empty too.
     *
     * Nobody is ever paid for bringing themselves in. A surrender books the prisoner in as their
     * own arresting officer, and an officer is free to cuff themselves - either way the treasury
     * would be funding an arrest that cost no police work, at a price that rises with how much
     * crime the payee committed first.
     *
     * @param officer       who made the arrest
     * @param prisoner      who was jailed, named in the ledger entry
     * @param jail          the jail region the prisoner was booked into, which resolves the payer
     * @param wantedLevel   the prisoner's wanted level as they were taken in, read before jailing
     *                      clears it
     */
    public void forArrest(
            @NotNull UUID officer,
            @NotNull UUID prisoner,
            @NotNull Region jail,
            int wantedLevel) {
        if (officer.equals(prisoner)) {
            return;
        }

        Optional<PayoutsSettings> loaded = payoutsConfig();
        if (loaded.isEmpty()) {
            return;
        }
        PayoutsSettings config = loaded.orElseThrow();
        if (!config.enabled()) {
            return;
        }

        double amount = config.forArrest(wantedLevel);
        if (amount <= 0) {
            return;
        }

        Map<String, String> placeholders = new HashMap<>();
        placeholders.put("%player%", PlayerNames.displayName(prisoner));
        placeholders.put("%wanted_level%", String.valueOf(wantedLevel));

        Optional<String> government = payingGovernment.get().of(jail)
                .or(() -> Optional.of(config.defaultArrestGovernment()).filter(_ -> config.hasDefaultArrestGovernment()));

        government.ifPresentOrElse(
                named -> pay(named, officer, amount,
                        "Arrest of " + PlayerNames.displayName(prisoner) + " (wanted level " + wantedLevel + ")",
                        "arresting " + PlayerNames.displayName(prisoner),
                        true, placeholders),
                () -> unfunded(officer, amount, "arresting " + PlayerNames.displayName(prisoner), true, placeholders));
    }

    /**
     * Pays every detective who held a case that closed as solved.
     * <p>
     * Each of them is paid the full amount rather than a share of one: the case was worked by all
     * of them, and splitting it would quietly penalise asking a colleague for help.
     *
     * @param investigation the case that was solved
     */
    public void forSolvedCase(@NotNull Investigation<?, ?> investigation) {
        Optional<PayoutsSettings> loaded = payoutsConfig();
        if (loaded.isEmpty()) {
            return;
        }
        PayoutsSettings config = loaded.orElseThrow();
        if (!config.enabled()) {
            return;
        }

        double amount = config.forSolvedCase(
                investigation.clues().size(), investigation.perpetrators().size());
        if (amount <= 0) {
            return;
        }

        List<PoliceRole> detectives = List.copyOf(investigation.detectives());
        if (detectives.isEmpty()) {
            return;
        }

        // The scene is what the case is about and what a jurisdiction would claim, so it names the
        // payer - the detective's own whereabouts when they press the button are beside the point.
        // Somewhere nobody claims falls to the configured default, which is how a murder outside
        // every town still pays the detectives who worked it.
        Location crimeScene = investigation.crimeLocation();
        String reference = CaseReference.label(investigation.uniqueIdentifier());

        Optional<String> government = payingGovernment.get().at(crimeScene)
                .or(() -> Optional.of(config.defaultSolvedCaseGovernment()).filter(_ -> config.hasDefaultSolvedCaseGovernment()));

        Map<String, String> placeholders = new HashMap<>(investigation.placeholders());

        for (PoliceRole detective : detectives) {
            String work = "solving " + placeholders.getOrDefault("%investigation_title%", reference);
            government.ifPresentOrElse(
                    named -> pay(named, detective.uniqueIdentifier(), amount,
                            "Case " + reference + " solved", work, false, placeholders),
                    () -> unfunded(detective.uniqueIdentifier(), amount, work, false, placeholders));
        }
    }

    /**
     * Makes the transfer and logs whatever came back.
     *
     * @param work what was done, as a gerund phrase - "arresting Steve", "solving Kaito Murder" -
     *             so it reads inside a sentence. Distinct from the ledger message a government sees
     */
    private void pay(
            @NotNull String government,
            @NotNull UUID recipient,
            double amount,
            @NotNull String ledgerMessage,
            @NotNull String work,
            boolean arrest,
            @NotNull Map<String, String> placeholders) {
        payoutService.get().pay(government, recipient, amount, ledgerMessage)
                .thenAccept(result -> report(result, recipient, amount, work, arrest, placeholders))
                .exceptionally(failed -> {
                    StyledLog.error(logger, "Payout", "Paying for " + work + " failed", failed);
                    report(PayoutService.PayoutResult.REFUSED, recipient, amount, work, arrest, placeholders);
                    return null;
                });
    }

    /**
     * Work no government is named for. Told the same way whether the money moved or not, so an
     * officer who is not paid knows it and why, rather than being left to notice a balance that
     * never changed.
     */
    private void unfunded(
            @NotNull UUID recipient,
            double amount,
            @NotNull String work,
            boolean arrest,
            @NotNull Map<String, String> placeholders) {
        report(PayoutService.PayoutResult.NO_GOVERNMENT, recipient, amount, work, arrest, placeholders);
    }

    /**
     * Says what happened, at a level that matches how much anyone can do about it.
     * <p>
     * A treasury that has run dry is an operator problem and is warned; a server without Treasury
     * is a deployment choice and is not worth a line per arrest.
     */
    private void report(
            @NotNull PayoutService.PayoutResult result,
            @NotNull UUID recipient,
            double amount,
            @NotNull String work,
            boolean arrest,
            @NotNull Map<String, String> placeholders) {

        notify(result, recipient, amount, work, arrest, placeholders);

        switch (result) {
            // Announced from the main thread: the transfer completes on Treasury's, and a
            // synchronous Bukkit event may not be fired from anywhere else.
            case SUCCESS, INSUFFICIENT_FUNDS, NO_GOVERNMENT, REFUSED -> {
                PayoutEvent event = new PayoutEvent(
                        result, recipient, amount, payoutService.get().format(amount), work, arrest);
                plugin.getServer().getScheduler().runTask(plugin, () -> events.publish(event));
            }
            case UNAVAILABLE, NOTHING_OWED -> {
                // Configuration, not news: see below.
            }
        }

        switch (result) {
            case SUCCESS -> StyledLog.debug(logger, "Payout",
                    "Paid " + amount + " to " + recipient + " for the " + work + ".");
            case INSUFFICIENT_FUNDS -> StyledLog.warn(logger, "Payout",
                    "The paying government cannot afford " + amount + " for the " + work
                            + ", so nobody was paid.");
            case NO_GOVERNMENT -> StyledLog.warn(logger, "Payout",
                    "The government funding the " + work + " has no treasury account, so nobody was paid.");
            case REFUSED -> StyledLog.warn(logger, "Payout",
                    "Treasury refused the payout for the " + work + ".");
            case UNAVAILABLE, NOTHING_OWED -> {
                // Treasury absent, or the amounts add to nothing. Both are configuration, and
                // neither is news once per arrest.
            }
        }
    }

    /**
     * Tells the officer or detective what happened to their pay.
     * <p>
     * Through the notification service rather than straight to the player, so somebody who logged
     * off between solving a case and the transfer completing still finds out.
     */
    private void notify(
            @NotNull PayoutService.PayoutResult result,
            @NotNull UUID recipient,
            double amount,
            @NotNull String work,
            boolean arrest,
            @NotNull Map<String, String> placeholders) {
        Optional<PayoutNotificationSettings> loaded = notificationConfig();
        if (loaded.isEmpty()) {
            return;
        }
        PayoutNotificationSettings config = loaded.orElseThrow();

        Map<String, String> resolved = new HashMap<>(placeholders);
        resolved.put("%amount%", payoutService.get().format(amount));
        resolved.put("%work%", work);

        Optional<Component> message = result == PayoutService.PayoutResult.SUCCESS
                ? config.getPaidNotification(arrest, resolved)
                : config.getNotPaidNotification(result, resolved);

        message.ifPresent(notification -> payoutNotificationService.get().notify(recipient, notification));
    }

    private @NotNull Optional<PayoutNotificationSettings> notificationConfig() {
        try {
            return Optional.of(payoutNotificationConfig.get());
        } catch (IllegalStateException notLoaded) {
            return Optional.empty();
        }
    }

    private @NotNull Optional<PayoutsSettings> payoutsConfig() {
        try {
            return Optional.of(payoutsConfig.get());
        } catch (IllegalStateException notLoaded) {
            return Optional.empty();
        }
    }
}
