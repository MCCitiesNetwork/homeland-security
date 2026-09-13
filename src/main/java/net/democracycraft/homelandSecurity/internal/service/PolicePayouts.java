package net.democracycraft.homelandSecurity.internal.service;

import net.democracycraft.homelandSecurity.api.util.event.EventPublisher;
import net.democracycraft.homelandSecurity.internal.gameplay.event.PayoutEvent;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.Region;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.service.PayoutService;
import net.democracycraft.homelandSecurity.api.util.CaseReference;
import net.democracycraft.homelandSecurity.api.util.PlayerNames;
import net.democracycraft.homelandSecurity.api.gameplay.roles.police.PoliceRole;
import net.democracycraft.homelandSecurity.internal.data.config.game.PayoutsConfig;
import net.democracycraft.homelandSecurity.internal.data.config.notification.PayoutNotificationConfig;
import net.kyori.adventure.text.Component;
import net.democracycraft.homelandSecurity.internal.util.StyledLog;
import org.bukkit.Location;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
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

    private final @NotNull HomelandSecurity plugin;
    private final @NotNull EventPublisher events;

    public PolicePayouts(@NotNull HomelandSecurity plugin, @NotNull EventPublisher events) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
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
            @Nullable Region jail,
            int wantedLevel) {
        if (officer.equals(prisoner)) {
            return;
        }

        PayoutsConfig config = payoutsConfig();
        if (config == null || !config.enabled()) {
            return;
        }

        double amount = config.forArrest(wantedLevel);
        if (amount <= 0) {
            return;
        }

        Map<String, String> placeholders = new HashMap<>();
        placeholders.put("%player%", PlayerNames.displayName(prisoner));
        placeholders.put("%wanted_level%", String.valueOf(wantedLevel));

        String government = plugin.getPayingGovernment().of(jail)
                .orElse(config.defaultArrestGovernment());

        pay(government, officer, amount,
                "Arrest of " + PlayerNames.displayName(prisoner) + " (wanted level " + wantedLevel + ")",
                "arresting " + PlayerNames.displayName(prisoner),
                true, placeholders);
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
        PayoutsConfig config = payoutsConfig();
        if (config == null || !config.enabled()) {
            return;
        }

        double amount = config.forSolvedCase(
                investigation.getClues().size(), investigation.getPerpetrators().size());
        if (amount <= 0) {
            return;
        }

        List<PoliceRole> detectives = List.copyOf(investigation.getDetectives());
        if (detectives.isEmpty()) {
            return;
        }

        // The scene is what the case is about and what a jurisdiction would claim, so it names the
        // payer - the detective's own whereabouts when they press the button are beside the point.
        // Somewhere nobody claims falls to the configured default, which is how a murder outside
        // every town still pays the detectives who worked it.
        Location crimeScene = investigation.getCrimeLocation();
        String reference = CaseReference.of(investigation.getUniqueIdentifier());

        String government = plugin.getPayingGovernment().at(crimeScene)
                .orElse(config.defaultSolvedCaseGovernment());

        Map<String, String> placeholders = new HashMap<>(investigation.getPlaceholders());

        for (PoliceRole detective : detectives) {
            pay(government, detective.getUniqueIdentifier(), amount,
                    "Case " + reference + " solved",
                    "solving " + placeholders.getOrDefault("%investigation_title%", reference),
                    false, placeholders);
        }
    }

    /**
     * Makes the transfer and logs whatever came back.
     *
     * @param work what was done, as a gerund phrase - "arresting Steve", "solving Kaito Murder" -
     *             so it reads inside a sentence. Distinct from the ledger message a government sees
     */
    private void pay(
            @Nullable String government,
            @NotNull UUID recipient,
            double amount,
            @NotNull String ledgerMessage,
            @NotNull String work,
            boolean arrest,
            @NotNull Map<String, String> placeholders) {

        // Told the same way whether the money moved or not, so an officer who is not paid knows it
        // and why, rather than being left to notice a balance that never changed.
        if (government == null) {
            report(PayoutService.PayoutResult.NO_GOVERNMENT, recipient, amount, work, arrest, placeholders);
            return;
        }

        plugin.getPayoutService().pay(government, recipient, amount, ledgerMessage)
                .thenAccept(result -> report(result, recipient, amount, work, arrest, placeholders))
                .exceptionally(failed -> {
                    StyledLog.error(plugin.getComponentLogger(), "Payout",
                            "Paying for " + work + " failed: " + failed.getMessage());
                    report(PayoutService.PayoutResult.REFUSED, recipient, amount, work, arrest, placeholders);
                    return null;
                });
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
                        result, recipient, amount, plugin.getPayoutService().format(amount), work, arrest);
                plugin.getServer().getScheduler().runTask(plugin, () -> events.publish(event));
            }
            case UNAVAILABLE, NOTHING_OWED -> {
                // Configuration, not news: see below.
            }
        }

        switch (result) {
            case SUCCESS -> StyledLog.debug(plugin.getComponentLogger(), "Payout",
                    "Paid " + amount + " to " + recipient + " for the " + work + ".");
            case INSUFFICIENT_FUNDS -> StyledLog.warn(plugin.getComponentLogger(), "Payout",
                    "The paying government cannot afford " + amount + " for the " + work
                            + ", so nobody was paid.");
            case NO_GOVERNMENT -> StyledLog.warn(plugin.getComponentLogger(), "Payout",
                    "The government funding the " + work + " has no treasury account, so nobody was paid.");
            case REFUSED -> StyledLog.warn(plugin.getComponentLogger(), "Payout",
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
        PayoutNotificationConfig config = notificationConfig();
        if (config == null) {
            return;
        }

        Map<String, String> resolved = new HashMap<>(placeholders);
        resolved.put("%amount%", plugin.getPayoutService().format(amount));
        resolved.put("%work%", work);

        Component message = result == PayoutService.PayoutResult.SUCCESS
                ? config.getPaidNotification(arrest, resolved)
                : config.getNotPaidNotification(result, resolved);

        plugin.getPayoutNotificationService().notify(recipient, message);
    }

    private @Nullable PayoutNotificationConfig notificationConfig() {
        try {
            return plugin.getPayoutNotificationConfig();
        } catch (IllegalStateException notLoaded) {
            return null;
        }
    }

    private @Nullable PayoutsConfig payoutsConfig() {
        try {
            return plugin.getPayoutsConfig();
        } catch (IllegalStateException notLoaded) {
            return null;
        }
    }
}
