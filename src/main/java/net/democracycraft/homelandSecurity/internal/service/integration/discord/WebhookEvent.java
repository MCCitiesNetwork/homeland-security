package net.democracycraft.homelandSecurity.internal.service.integration.discord;

import net.democracycraft.homelandSecurity.api.gameplay.investigation.InvestigationStatus;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * The things a Discord webhook can be told about, by the name an operator writes in
 * {@code discord-webhooks-config.yml}.
 * <p>
 * One entry per case status rather than one for "the status changed", so a public channel can hear
 * that a case was solved without hearing every claim and search along the way. Only
 * {@link #CASE_SUSPECTS_NAMED} and {@link #CHARGE_VOIDED} name a suspect, each as an event of its own
 * so a channel hears it only by listing it: a webhook is often a public channel, and who did it is
 * what the detectives find out.
 */
public enum WebhookEvent {

    PLAYER_JAILED("player-jailed"),
    PLAYER_RELEASED("player-released"),
    PLAYER_ESCAPED("player-escaped"),
    PLAYER_RECAPTURED("player-recaptured"),
    PLAYER_SURRENDERED("player-surrendered"),
    PLAYER_CHARGED("player-charged"),
    BAIL_PAID("bail-paid"),
    WANTED_LEVEL_CHANGED("wanted-level-changed"),
    WANTED_PLAYER_JOINED("wanted-player-joined"),
    KILL_LIMIT_REACHED("kill-limit-reached"),
    CASE_CREATED("case-created"),
    /** Staff only by nature: the one event that names who the case blames. */
    CASE_SUSPECTS_NAMED("case-suspects-named"),
    CASE_REPORTED("case-reported"),
    CASE_NOT_REPORTED("case-not-reported"),
    CASE_OPEN("case-open"),
    CASE_SEARCHED("case-searched"),
    CASE_SOLVED("case-solved"),
    CASE_COLD("case-cold"),
    DETECTIVE_ASSIGNED("detective-assigned"),
    DETECTIVE_UNASSIGNED("detective-unassigned"),
    PAYOUT_MADE("payout-made"),
    PAYOUT_REFUSED("payout-refused"),
    DUEL_STARTED("duel-started"),
    DUEL_ENDED("duel-ended"),
    /** Names no suspect: the case, who voided it and why. */
    CASE_VOIDED("case-voided"),
    /** Staff only by nature: names the player whose charge was voided. */
    CHARGE_VOIDED("charge-voided");

    private final String key;

    WebhookEvent(@NotNull String key) {
        this.key = key;
    }

    /** The name written in the config file. */
    public @NotNull String key() {
        return key;
    }

    /** The event for a name out of the config file, or null when no event has that name. */
    public static @Nullable WebhookEvent byKey(@Nullable String key) {
        if (key == null) {
            return null;
        }
        String wanted = key.trim().toLowerCase(Locale.ROOT);
        for (WebhookEvent event : values()) {
            if (event.key.equals(wanted)) {
                return event;
            }
        }
        return null;
    }

    /** The event that announces a case arriving at this status. */
    public static @NotNull WebhookEvent forStatus(@NotNull InvestigationStatus status) {
        return switch (status) {
            case REPORTED -> CASE_REPORTED;
            case NOT_REPORTED -> CASE_NOT_REPORTED;
            case OPEN -> CASE_OPEN;
            case SEARCHED -> CASE_SEARCHED;
            case SOLVED -> CASE_SOLVED;
            case COLD -> CASE_COLD;
        };
    }

    /** Every name, comma-separated, for a warning that has to say what would have been valid. */
    public static @NotNull String allKeys() {
        return Arrays.stream(values()).map(WebhookEvent::key).collect(Collectors.joining(", "));
    }
}
