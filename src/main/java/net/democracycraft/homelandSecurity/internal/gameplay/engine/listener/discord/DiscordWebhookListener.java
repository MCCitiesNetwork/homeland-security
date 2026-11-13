package net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.discord;

import net.democracycraft.homelandSecurity.api.data.record.JailHistoryDto;
import net.democracycraft.homelandSecurity.api.data.record.WantedLevelHistoryEntryDto;
import net.democracycraft.homelandSecurity.api.gameplay.engine.events.investigation.InvestigationCreateEvent;
import net.democracycraft.homelandSecurity.api.gameplay.engine.events.investigation.InvestigationStatusChangeEvent;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.InvestigationStatus;
import net.democracycraft.homelandSecurity.api.gameplay.roles.police.PoliceRole;
import net.democracycraft.homelandSecurity.api.util.CaseReference;
import net.democracycraft.homelandSecurity.api.util.DisplayValues;
import net.democracycraft.homelandSecurity.api.util.PlayerNames;
import net.democracycraft.homelandSecurity.internal.data.config.notification.DiscordWebhookConfig;
import net.democracycraft.homelandSecurity.api.gameplay.roles.perpetrator.Perpetrator;
import net.democracycraft.homelandSecurity.internal.gameplay.event.BailPaidEvent;
import net.democracycraft.homelandSecurity.internal.gameplay.event.CaseDetectiveAssignedEvent;
import net.democracycraft.homelandSecurity.internal.gameplay.event.CaseDetectiveUnassignedEvent;
import net.democracycraft.homelandSecurity.internal.gameplay.event.CaseVoidedEvent;
import net.democracycraft.homelandSecurity.internal.gameplay.event.ChargeVoidedEvent;
import net.democracycraft.homelandSecurity.internal.gameplay.event.DuelEndedEvent;
import net.democracycraft.homelandSecurity.internal.gameplay.event.DuelStartedEvent;
import net.democracycraft.homelandSecurity.internal.gameplay.event.KillLimitReachedEvent;
import net.democracycraft.homelandSecurity.internal.gameplay.event.PayoutEvent;
import net.democracycraft.homelandSecurity.internal.gameplay.event.PlayerChargedEvent;
import net.democracycraft.homelandSecurity.internal.gameplay.event.PlayerEscapedEvent;
import net.democracycraft.homelandSecurity.internal.gameplay.event.PlayerJailedEvent;
import net.democracycraft.homelandSecurity.internal.gameplay.event.PlayerRecapturedEvent;
import net.democracycraft.homelandSecurity.internal.gameplay.event.PlayerReleasedEvent;
import net.democracycraft.homelandSecurity.internal.gameplay.event.PlayerSurrenderedEvent;
import net.democracycraft.homelandSecurity.internal.gameplay.event.WantedLevelChangedEvent;
import net.democracycraft.homelandSecurity.internal.gameplay.event.WantedPlayerJoinedEvent;
import net.democracycraft.homelandSecurity.internal.service.integration.discord.WebhookEvent;
import net.democracycraft.homelandSecurity.internal.service.integration.discord.WebhookMessage;
import net.democracycraft.homelandSecurity.internal.service.integration.discord.WebhookSender;
import net.democracycraft.homelandSecurity.internal.util.DurationUtil;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.net.URI;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Tells Discord about arrests, releases, wanted levels and case activity, through the webhooks
 * {@code discord-webhooks-config.yml} gives each event.
 * <p>
 * Each handler does the same three things: asks whether anything listens for the event, and if so
 * reads the names and labels off the event into plain strings, renders the message once, and hands
 * it to the sender for every webhook that listed the event. Nothing live - no {@code Player}, no
 * {@code Investigation} - goes past this class, because the sending happens on another thread
 * after the event has finished.
 * <p>
 * Which case is posted about is decided by the event alone. A status change always carries the
 * case, so the case's own perpetrators are never read here: a public channel that takes
 * {@code case-open} would otherwise be told who the suspect is.
 */
public final class DiscordWebhookListener implements Listener {

    private final Supplier<DiscordWebhookConfig> config;
    private final WebhookSender sender;

    public DiscordWebhookListener(@NotNull Supplier<DiscordWebhookConfig> config, @NotNull WebhookSender sender) {
        this.config = config;
        this.sender = sender;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerJailed(@NotNull PlayerJailedEvent event) {
        post(WebhookEvent.PLAYER_JAILED, () -> {
            JailHistoryDto jail = event.getJailHistory();
            Map<String, String> placeholders = new HashMap<>();
            placeholders.put("%player_name%", event.getPlayer().getName());
            placeholders.put("%jail_name%", event.getRegion().getIdentifier());
            placeholders.put("%reason%", text(jail.reason()));
            placeholders.put("%duration%", jail.sentenceLengthMs() == null ? "" : DurationUtil.format(jail.sentenceLengthMs()));
            placeholders.put("%officer_name%", actor(jail.actorIdentifier()));
            return placeholders;
        });
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerReleased(@NotNull PlayerReleasedEvent event) {
        post(WebhookEvent.PLAYER_RELEASED, () -> {
            JailHistoryDto jail = event.getJailHistory();
            Map<String, String> placeholders = new HashMap<>();
            placeholders.put("%player_name%", PlayerNames.displayName(event.getPlayer().getUniqueId()));
            placeholders.put("%jail_name%", text(jail.jailRegionIdentifier()));
            placeholders.put("%reason%", text(jail.reason()));
            return placeholders;
        });
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onWantedLevelChanged(@NotNull WantedLevelChangedEvent event) {
        post(WebhookEvent.WANTED_LEVEL_CHANGED, () -> {
            WantedLevelHistoryEntryDto change = event.getWantedLevelChange();
            Map<String, String> placeholders = new HashMap<>();
            placeholders.put("%player_name%", PlayerNames.displayName(event.getPlayerUniqueIdentifier()));
            placeholders.put("%previous_level%", Integer.toString(change.previousWantedLevel()));
            placeholders.put("%new_level%", Integer.toString(change.newWantedLevel()));
            placeholders.put("%reason%", text(change.reason()));
            placeholders.put("%actor_name%", actor(change.actorIdentifier()));
            return placeholders;
        });
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerEscaped(@NotNull PlayerEscapedEvent event) {
        post(WebhookEvent.PLAYER_ESCAPED, () -> Map.of(
                "%player_name%", event.getPlayer().getName(),
                "%remaining_time%", DurationUtil.format(event.getRemainingSentenceMs())));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerRecaptured(@NotNull PlayerRecapturedEvent event) {
        post(WebhookEvent.PLAYER_RECAPTURED, () -> {
            JailHistoryDto jail = event.getJailHistory();
            Map<String, String> placeholders = new HashMap<>();
            placeholders.put("%player_name%", event.getPlayer().getName());
            placeholders.put("%jail_name%", text(jail.jailRegionIdentifier()));
            placeholders.put("%reason%", text(jail.reason()));
            placeholders.put("%officer_name%", actor(jail.actorIdentifier()));
            return placeholders;
        });
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerSurrendered(@NotNull PlayerSurrenderedEvent event) {
        post(WebhookEvent.PLAYER_SURRENDERED, () -> Map.of(
                "%player_name%", event.getPlayer().getName(),
                "%jail_name%", event.getJail().getIdentifier(),
                "%wanted_level%", Integer.toString(event.getWantedLevel())));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerCharged(@NotNull PlayerChargedEvent event) {
        post(WebhookEvent.PLAYER_CHARGED, () -> Map.of(
                "%player_name%", event.getSuspect().getName(),
                "%officer_name%", event.getOfficer().getName(),
                "%charges%", String.join(", ", event.getCharges()),
                "%room_name%", event.getRoom().getIdentifier()));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onBailPaid(@NotNull BailPaidEvent event) {
        post(WebhookEvent.BAIL_PAID, () -> Map.of(
                "%player_name%", PlayerNames.displayName(event.getPrisonerUniqueIdentifier()),
                "%payer_name%", event.getPayer().getName(),
                "%amount%", event.getFormattedAmount(),
                "%jail_name%", event.getJailRegionIdentifier()));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onWantedPlayerJoined(@NotNull WantedPlayerJoinedEvent event) {
        post(WebhookEvent.WANTED_PLAYER_JOINED, () -> Map.of(
                "%player_name%", event.getPlayer().getName(),
                "%wanted_level%", Integer.toString(event.getWantedLevel())));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onKillLimitReached(@NotNull KillLimitReachedEvent event) {
        post(WebhookEvent.KILL_LIMIT_REACHED, () -> Map.of(
                "%player_name%", event.getKiller().getName(),
                "%victim_name%", event.getVictimUniqueIdentifier() == null
                        ? "" : PlayerNames.displayName(event.getVictimUniqueIdentifier()),
                "%limit%", Integer.toString(event.getLimit()),
                "%remaining_time%", DurationUtil.format(event.getRemainingMs())));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onInvestigationCreated(@NotNull InvestigationCreateEvent event) {
        Investigation<?, ?> investigation = event.getInvestigation();
        post(WebhookEvent.CASE_CREATED, () -> casePlaceholders(investigation, investigation.getStatus(), null));

        // Its own event, never folded into case-created: only a webhook that lists it by name is
        // told who the case blames.
        List<UUID> suspects = new ArrayList<>();
        for (Perpetrator perpetrator : investigation.getPerpetrators()) {
            suspects.add(perpetrator.getUniqueIdentifier());
        }
        if (!suspects.isEmpty()) {
            post(WebhookEvent.CASE_SUSPECTS_NAMED, () -> {
                Map<String, String> placeholders = casePlaceholders(investigation, investigation.getStatus(), null);
                placeholders.put("%suspect_names%", PlayerNames.displayNames(suspects));
                return placeholders;
            });
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onInvestigationStatusChanged(@NotNull InvestigationStatusChangeEvent event) {
        post(WebhookEvent.forStatus(event.getNewStatus()),
                () -> casePlaceholders(event.getInvestigation(), event.getNewStatus(), event.getOldStatus()));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDetectiveAssigned(@NotNull CaseDetectiveAssignedEvent event) {
        post(WebhookEvent.DETECTIVE_ASSIGNED, () -> detectivePlaceholders(event.getInvestigation(), event.getDetectiveUniqueIdentifier()));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDetectiveUnassigned(@NotNull CaseDetectiveUnassignedEvent event) {
        post(WebhookEvent.DETECTIVE_UNASSIGNED, () -> detectivePlaceholders(event.getInvestigation(), event.getDetectiveUniqueIdentifier()));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPayout(@NotNull PayoutEvent event) {
        post(event.isPaid() ? WebhookEvent.PAYOUT_MADE : WebhookEvent.PAYOUT_REFUSED, () -> Map.of(
                "%officer_name%", PlayerNames.displayName(event.getRecipientUniqueIdentifier()),
                "%amount%", event.getFormattedAmount(),
                "%work%", event.getWork(),
                "%result%", key(event.getResult())));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDuelStarted(@NotNull DuelStartedEvent event) {
        post(WebhookEvent.DUEL_STARTED, () -> Map.of(
                "%challenger_name%", PlayerNames.displayName(event.getDuel().challenger()),
                "%challenged_name%", PlayerNames.displayName(event.getDuel().challenged()),
                "%duration%", DurationUtil.format(event.getDurationMs())));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDuelEnded(@NotNull DuelEndedEvent event) {
        post(WebhookEvent.DUEL_ENDED, () -> Map.of(
                "%challenger_name%", PlayerNames.displayName(event.getDuel().challenger()),
                "%challenged_name%", PlayerNames.displayName(event.getDuel().challenged()),
                "%cause%", key(event.getCause()),
                "%ended_by_name%", event.getEndedBy() == null ? "" : PlayerNames.displayName(event.getEndedBy())));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onCaseVoided(@NotNull CaseVoidedEvent event) {
        post(WebhookEvent.CASE_VOIDED, () -> Map.of(
                "%case_reference%", CaseReference.of(event.getCaseId()),
                "%voided_by%", PlayerNames.displayName(event.getVoidedBy()),
                "%reason%", event.getReason(),
                "%charges%", Integer.toString(event.getChargesErased())));
    }

    // Its own event, never folded into case-voided: it names the player charged, so only a webhook
    // that lists it by name is told.
    @EventHandler(priority = EventPriority.MONITOR)
    public void onChargeVoided(@NotNull ChargeVoidedEvent event) {
        post(WebhookEvent.CHARGE_VOIDED, () -> Map.of(
                "%player_name%", PlayerNames.displayName(event.getCriminal()),
                "%points%", Integer.toString(event.getWantedPoints()),
                "%case_reference%", event.getCaseId().map(CaseReference::of).orElse(""),
                "%voided_by%", PlayerNames.displayName(event.getVoidedBy()),
                "%reason%", event.getReason()));
    }

    /**
     * Renders and fans out one event. The placeholders are built only once somebody is known to be
     * listening, since building them resolves names.
     */
    void post(@NotNull WebhookEvent event, @NotNull Supplier<Map<String, String>> placeholders) {
        DiscordWebhookConfig current;
        try {
            current = config.get();
        } catch (IllegalStateException notLoadedYet) {
            return;
        }
        if (!current.posts(event)) {
            return;
        }
        Optional<WebhookMessage> message = current.render(event, placeholders.get());
        if (message.isEmpty() || message.get().isEmpty()) {
            return;
        }
        String body = message.get().toJson();
        for (URI url : current.webhooksFor(event)) {
            sender.send(url, body);
        }
    }

    private static @NotNull Map<String, String> casePlaceholders(
            @NotNull Investigation<?, ?> investigation,
            @NotNull InvestigationStatus status,
            @Nullable InvestigationStatus previous
    ) {
        List<UUID> detectives = new ArrayList<>();
        for (PoliceRole detective : investigation.getDetectives()) {
            detectives.add(detective.getUniqueIdentifier());
        }
        Map<String, String> placeholders = new HashMap<>();
        placeholders.put("%case_reference%", CaseReference.of(investigation.getUniqueIdentifier()));
        placeholders.put("%case_title%", PlainTextComponentSerializer.plainText().serialize(investigation.getTitle()));
        placeholders.put("%victim_name%", PlayerNames.displayName(investigation.getVictim().getUniqueIdentifier()));
        placeholders.put("%status%", DisplayValues.status(status));
        placeholders.put("%previous_status%", previous == null ? "" : DisplayValues.status(previous));
        placeholders.put("%detective_names%", PlayerNames.displayNames(detectives));
        return placeholders;
    }

    private static @NotNull Map<String, String> detectivePlaceholders(@NotNull Investigation<?, ?> investigation, @NotNull UUID detective) {
        Map<String, String> placeholders = casePlaceholders(investigation, investigation.getStatus(), null);
        placeholders.put("%detective_name%", PlayerNames.displayName(detective));
        return placeholders;
    }

    /** An enum constant as it is written in the config comments: {@code insufficient-funds}, {@code time}. */
    private static @NotNull String key(@NotNull Enum<?> constant) {
        return constant.name().toLowerCase(Locale.ROOT).replace('_', '-');
    }

    /** A player's name for a stored actor, or nothing when no player in particular did it. */
    private static @NotNull String actor(@Nullable String actorIdentifier) {
        return actorIdentifier == null || actorIdentifier.isBlank() ? "" : PlayerNames.displayActor(actorIdentifier, null);
    }

    private static @NotNull String text(@Nullable String value) {
        return value == null ? "" : value;
    }
}
