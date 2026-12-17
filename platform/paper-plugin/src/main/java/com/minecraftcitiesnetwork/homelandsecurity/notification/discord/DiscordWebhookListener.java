package com.minecraftcitiesnetwork.homelandsecurity.notification.discord;

import com.minecraftcitiesnetwork.homelandsecurity.api.record.JailHistoryDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.WantedLevelHistoryEntryDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationCreateEvent;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationStatusChangeEvent;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.Investigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationStatus;
import com.minecraftcitiesnetwork.homelandsecurity.api.role.police.PoliceRole;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.CaseReference;
import com.minecraftcitiesnetwork.homelandsecurity.api.util.DisplayValues;
import com.minecraftcitiesnetwork.homelandsecurity.api.profile.PlayerNames;
import com.minecraftcitiesnetwork.homelandsecurity.api.role.perpetrator.Perpetrator;
import com.minecraftcitiesnetwork.homelandsecurity.jail.bail.BailPaidEvent;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.CaseDetectiveAssignedEvent;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.CaseDetectiveUnassignedEvent;
import com.minecraftcitiesnetwork.homelandsecurity.record.voiding.CaseVoidedEvent;
import com.minecraftcitiesnetwork.homelandsecurity.record.voiding.ChargeVoidedEvent;
import com.minecraftcitiesnetwork.homelandsecurity.duel.DuelEndedEvent;
import com.minecraftcitiesnetwork.homelandsecurity.duel.DuelStartedEvent;
import com.minecraftcitiesnetwork.homelandsecurity.killlimit.KillLimitReachedEvent;
import com.minecraftcitiesnetwork.homelandsecurity.economy.PayoutEvent;
import com.minecraftcitiesnetwork.homelandsecurity.jail.processing.PlayerChargedEvent;
import com.minecraftcitiesnetwork.homelandsecurity.jail.escape.PlayerEscapedEvent;
import com.minecraftcitiesnetwork.homelandsecurity.jail.PlayerJailedEvent;
import com.minecraftcitiesnetwork.homelandsecurity.jail.escape.PlayerRecapturedEvent;
import com.minecraftcitiesnetwork.homelandsecurity.jail.PlayerReleasedEvent;
import com.minecraftcitiesnetwork.homelandsecurity.jail.surrender.PlayerSurrenderedEvent;
import com.minecraftcitiesnetwork.homelandsecurity.record.wanted.WantedLevelChangedEvent;
import com.minecraftcitiesnetwork.homelandsecurity.record.wanted.WantedPlayerJoinedEvent;
import com.minecraftcitiesnetwork.homelandsecurity.util.DurationUtil;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.jetbrains.annotations.NotNull;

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

    private final @NotNull Supplier<DiscordWebhookConfig> config;
    private final @NotNull WebhookSender sender;

    public DiscordWebhookListener(@NotNull Supplier<DiscordWebhookConfig> config, @NotNull WebhookSender sender) {
        this.config = config;
        this.sender = sender;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerJailed(@NotNull PlayerJailedEvent event) {
        post(WebhookEvent.PLAYER_JAILED, () -> {
            JailHistoryDto jail = event.jailHistory();
            Map<String, String> placeholders = new HashMap<>();
            placeholders.put("%player_name%", event.player().getName());
            placeholders.put("%jail_name%", event.region().identifier());
            placeholders.put("%reason%", jail.reason().orElse(""));
            placeholders.put("%duration%", jail.sentenceLengthMs().isEmpty() ? "" : DurationUtil.format(jail.sentenceLengthMs().getAsLong()));
            placeholders.put("%officer_name%", actor(jail.actorIdentifier().orElse("")));
            return placeholders;
        });
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerReleased(@NotNull PlayerReleasedEvent event) {
        post(WebhookEvent.PLAYER_RELEASED, () -> {
            JailHistoryDto jail = event.jailHistory();
            Map<String, String> placeholders = new HashMap<>();
            placeholders.put("%player_name%", PlayerNames.displayName(event.player().getUniqueId()));
            placeholders.put("%jail_name%", jail.jailRegionIdentifier().orElse(""));
            placeholders.put("%reason%", jail.reason().orElse(""));
            return placeholders;
        });
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onWantedLevelChanged(@NotNull WantedLevelChangedEvent event) {
        post(WebhookEvent.WANTED_LEVEL_CHANGED, () -> {
            WantedLevelHistoryEntryDto change = event.wantedLevelChange();
            Map<String, String> placeholders = new HashMap<>();
            placeholders.put("%player_name%", PlayerNames.displayName(event.playerUniqueIdentifier()));
            placeholders.put("%previous_level%", Integer.toString(change.previousWantedLevel()));
            placeholders.put("%new_level%", Integer.toString(change.newWantedLevel()));
            placeholders.put("%reason%", change.reason().orElse(""));
            placeholders.put("%actor_name%", actor(change.actorIdentifier().orElse("")));
            return placeholders;
        });
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerEscaped(@NotNull PlayerEscapedEvent event) {
        post(WebhookEvent.PLAYER_ESCAPED, () -> Map.of(
                "%player_name%", event.player().getName(),
                "%remaining_time%", DurationUtil.format(event.remainingSentenceMs())));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerRecaptured(@NotNull PlayerRecapturedEvent event) {
        post(WebhookEvent.PLAYER_RECAPTURED, () -> {
            JailHistoryDto jail = event.jailHistory();
            Map<String, String> placeholders = new HashMap<>();
            placeholders.put("%player_name%", event.player().getName());
            placeholders.put("%jail_name%", jail.jailRegionIdentifier().orElse(""));
            placeholders.put("%reason%", jail.reason().orElse(""));
            placeholders.put("%officer_name%", actor(jail.actorIdentifier().orElse("")));
            return placeholders;
        });
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerSurrendered(@NotNull PlayerSurrenderedEvent event) {
        post(WebhookEvent.PLAYER_SURRENDERED, () -> Map.of(
                "%player_name%", event.player().getName(),
                "%jail_name%", event.jail().identifier(),
                "%wanted_level%", Integer.toString(event.wantedLevel())));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerCharged(@NotNull PlayerChargedEvent event) {
        post(WebhookEvent.PLAYER_CHARGED, () -> Map.of(
                "%player_name%", event.suspect().getName(),
                "%officer_name%", event.officer().getName(),
                "%charges%", String.join(", ", event.charges()),
                "%room_name%", event.room().identifier()));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onBailPaid(@NotNull BailPaidEvent event) {
        post(WebhookEvent.BAIL_PAID, () -> Map.of(
                "%player_name%", PlayerNames.displayName(event.prisonerUniqueIdentifier()),
                "%payer_name%", event.payer().getName(),
                "%amount%", event.formattedAmount(),
                "%jail_name%", event.jailRegionIdentifier()));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onWantedPlayerJoined(@NotNull WantedPlayerJoinedEvent event) {
        post(WebhookEvent.WANTED_PLAYER_JOINED, () -> Map.of(
                "%player_name%", event.player().getName(),
                "%wanted_level%", Integer.toString(event.wantedLevel())));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onKillLimitReached(@NotNull KillLimitReachedEvent event) {
        post(WebhookEvent.KILL_LIMIT_REACHED, () -> Map.of(
                "%player_name%", event.killer().getName(),
                "%victim_name%", event.victimUniqueIdentifier().map(PlayerNames::displayName).orElse(""),
                "%limit%", Integer.toString(event.limit()),
                "%remaining_time%", DurationUtil.format(event.remainingMs())));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onInvestigationCreated(@NotNull InvestigationCreateEvent event) {
        Investigation<?, ?> investigation = event.investigation();
        post(WebhookEvent.CASE_CREATED, () -> casePlaceholders(investigation, investigation.status()));

        // Its own event, never folded into case-created: only a webhook that lists it by name is
        // told who the case blames.
        List<UUID> suspects = new ArrayList<>();
        for (Perpetrator perpetrator : investigation.perpetrators()) {
            suspects.add(perpetrator.uniqueIdentifier());
        }
        if (!suspects.isEmpty()) {
            post(WebhookEvent.CASE_SUSPECTS_NAMED, () -> {
                Map<String, String> placeholders = casePlaceholders(investigation, investigation.status());
                placeholders.put("%suspect_names%", PlayerNames.displayNames(suspects));
                return placeholders;
            });
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onInvestigationStatusChanged(@NotNull InvestigationStatusChangeEvent event) {
        post(WebhookEvent.forStatus(event.newStatus()),
                () -> casePlaceholders(event.investigation(), event.newStatus(), event.oldStatus()));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDetectiveAssigned(@NotNull CaseDetectiveAssignedEvent event) {
        post(WebhookEvent.DETECTIVE_ASSIGNED, () -> detectivePlaceholders(event.investigation(), event.detectiveUniqueIdentifier()));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDetectiveUnassigned(@NotNull CaseDetectiveUnassignedEvent event) {
        post(WebhookEvent.DETECTIVE_UNASSIGNED, () -> detectivePlaceholders(event.investigation(), event.detectiveUniqueIdentifier()));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPayout(@NotNull PayoutEvent event) {
        post(event.isPaid() ? WebhookEvent.PAYOUT_MADE : WebhookEvent.PAYOUT_REFUSED, () -> Map.of(
                "%officer_name%", PlayerNames.displayName(event.recipientUniqueIdentifier()),
                "%amount%", event.formattedAmount(),
                "%work%", event.work(),
                "%result%", key(event.result())));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDuelStarted(@NotNull DuelStartedEvent event) {
        post(WebhookEvent.DUEL_STARTED, () -> Map.of(
                "%challenger_name%", PlayerNames.displayName(event.duel().challenger()),
                "%challenged_name%", PlayerNames.displayName(event.duel().challenged()),
                "%duration%", DurationUtil.format(event.durationMs())));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDuelEnded(@NotNull DuelEndedEvent event) {
        post(WebhookEvent.DUEL_ENDED, () -> Map.of(
                "%challenger_name%", PlayerNames.displayName(event.duel().challenger()),
                "%challenged_name%", PlayerNames.displayName(event.duel().challenged()),
                "%cause%", key(event.cause()),
                "%ended_by_name%", event.endedBy().map(PlayerNames::displayName).orElse("")));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onCaseVoided(@NotNull CaseVoidedEvent event) {
        post(WebhookEvent.CASE_VOIDED, () -> Map.of(
                "%case_reference%", CaseReference.label(event.caseId()),
                "%voided_by%", PlayerNames.displayName(event.voidedBy()),
                "%reason%", event.reason(),
                "%charges%", Integer.toString(event.chargesErased())));
    }

    // Its own event, never folded into case-voided: it names the player charged, so only a webhook
    // that lists it by name is told.
    @EventHandler(priority = EventPriority.MONITOR)
    public void onChargeVoided(@NotNull ChargeVoidedEvent event) {
        post(WebhookEvent.CHARGE_VOIDED, () -> Map.of(
                "%player_name%", PlayerNames.displayName(event.criminal()),
                "%points%", Integer.toString(event.wantedPoints()),
                "%case_reference%", event.caseId().map(CaseReference::label).orElse(""),
                "%voided_by%", PlayerNames.displayName(event.voidedBy()),
                "%reason%", event.reason()));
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
            @NotNull InvestigationStatus status
    ) {
        return casePlaceholders(investigation, status, "");
    }

    private static @NotNull Map<String, String> casePlaceholders(
            @NotNull Investigation<?, ?> investigation,
            @NotNull InvestigationStatus status,
            @NotNull InvestigationStatus previous
    ) {
        return casePlaceholders(investigation, status, DisplayValues.status(previous));
    }

    private static @NotNull Map<String, String> casePlaceholders(
            @NotNull Investigation<?, ?> investigation,
            @NotNull InvestigationStatus status,
            @NotNull String previousStatus
    ) {
        List<UUID> detectives = new ArrayList<>();
        for (PoliceRole detective : investigation.detectives()) {
            detectives.add(detective.uniqueIdentifier());
        }
        Map<String, String> placeholders = new HashMap<>();
        placeholders.put("%case_reference%", CaseReference.label(investigation.uniqueIdentifier()));
        placeholders.put("%case_title%", PlainTextComponentSerializer.plainText().serialize(investigation.title()));
        placeholders.put("%victim_name%", PlayerNames.displayName(investigation.victim().uniqueIdentifier()));
        placeholders.put("%status%", DisplayValues.status(status));
        placeholders.put("%previous_status%", previousStatus);
        placeholders.put("%detective_names%", PlayerNames.displayNames(detectives));
        return placeholders;
    }

    private static @NotNull Map<String, String> detectivePlaceholders(@NotNull Investigation<?, ?> investigation, @NotNull UUID detective) {
        Map<String, String> placeholders = casePlaceholders(investigation, investigation.status());
        placeholders.put("%detective_name%", PlayerNames.displayName(detective));
        return placeholders;
    }

    /** An enum constant as it is written in the config comments: {@code insufficient-funds}, {@code time}. */
    private static @NotNull String key(@NotNull Enum<?> constant) {
        return constant.name().toLowerCase(Locale.ROOT).replace('_', '-');
    }

    /** A player's name for a stored actor, or nothing when no player in particular did it. */
    private static @NotNull String actor(@NotNull String actorIdentifier) {
        return actorIdentifier.isBlank() ? "" : PlayerNames.displayActor(actorIdentifier);
    }

}
