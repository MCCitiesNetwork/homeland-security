package com.minecraftcitiesnetwork.homelandsecurity.investigation.lifecycle;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.CaseReference;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.DetectiveAssignedEvent;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.Investigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.permission.HomelandSecurityPermission;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.InvestigationLifecycleSettings;
import com.minecraftcitiesnetwork.homelandsecurity.text.MessageKeys;
import com.minecraftcitiesnetwork.homelandsecurity.text.Messages;
import com.minecraftcitiesnetwork.homelandsecurity.util.StyledLog;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;
import java.util.logging.Logger;

/**
 * Taking a case as its detective.
 * <p>
 * This lived inside the report screen, which meant claiming was only reachable by opening that
 * screen first: the case board could show a case and name the action, but had to send a detective
 * through a second dialog to perform it. The rules are the same wherever it is asked for, so they
 * live apart from any one screen that asks.
 */
public final class CaseClaim {

    private CaseClaim() {
    }

    /** What a claim came to. */
    public sealed interface Result {

        /** The case is now the player's. */
        record Claimed(@NotNull Investigation<?, ?> investigation) implements Result {
        }

        /** The claim was turned down, or did not finish. {@code messageKey} is the line in {@code messages.yml} that says why. */
        record Refused(@NotNull String messageKey) implements Result {
        }
    }

    /**
     * Assigns the player as detective if every rule allows it. Completes on the main thread, once
     * the case is theirs or the claim is turned down, so the caller shows the answer where the
     * player is looking.
     */
    public static @NotNull CompletableFuture<Result> attempt(
            @NotNull Player player,
            @NotNull Plugin plugin, @NotNull Logger logger, @NotNull Supplier<InvestigationManager> investigationManagerSupplier,
            @NotNull Supplier<InvestigationLifecycleSettings> investigationLifecycleConfigSupplier,
            @NotNull Supplier<InvestigationLifecycleService> investigationLifecycleService,
            @NotNull UUID investigationId) {
        Investigation<?, ?> investigation;
        switch (check(player, investigationManagerSupplier, investigationLifecycleConfigSupplier, investigationId)) {
            case Check.Refusal refusal -> {
                return refused(refusal.messageKey());
            }
            case Check.Claimable claimable -> investigation = claimable.investigation();
        }
        UUID playerId = player.getUniqueId();

        // Checked again here, and a claim runs on the main thread only: claim() assigns the detective
        // before it returns, so a second click sees the case taken.
        if (investigation.isDetective(playerId) || !investigation.status().isClaimable()) {
            return refused(MessageKeys.EMERGENCY_CLAIM_CASE_TAKEN);
        }
        CompletableFuture<Void> claim = investigationLifecycleService.get().claim(investigation, playerId);

        new DetectiveAssignedEvent(player, investigation, player).callEvent();

        CompletableFuture<Result> result = new CompletableFuture<>();
        claim.whenComplete((_, failed) -> plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (failed != null) {
                StyledLog.error(logger, "Emergency", "Failed to start investigation progress session", failed);
                result.complete(new Result.Refused(MessageKeys.EMERGENCY_CLAIM_PROGRESS_TRACKING_FAILED));
                return;
            }
            announce(player, investigationId);
            result.complete(new Result.Claimed(investigation));
        }));
        return result;
    }

    /**
     * Why the player could not claim the case now, as the key of the line in {@code messages.yml}
     * that says so, or empty when they could. The checks {@link #attempt} makes before it claims, in
     * the same order, so a screen that asks this before the click gives the same reason the click
     * would. Main thread.
     */
    public static @NotNull Optional<String> refusal(
            @NotNull Player player,
            @NotNull Supplier<InvestigationManager> investigationManagerSupplier,
            @NotNull Supplier<InvestigationLifecycleSettings> investigationLifecycleConfigSupplier,
            @NotNull UUID investigationId) {
        return check(player, investigationManagerSupplier, investigationLifecycleConfigSupplier, investigationId) instanceof Check.Refusal refusal
                ? Optional.of(refusal.messageKey())
                : Optional.empty();
    }

    /** What the checks before a claim came to: the case to claim, or why not. */
    private sealed interface Check {

        static @NotNull Check refused(@NotNull String messageKey) {
            return new Refusal(messageKey);
        }

        /** Nothing refused the claim. */
        record Claimable(@NotNull Investigation<?, ?> investigation) implements Check {
        }

        /** {@code messageKey} is the line in {@code messages.yml} that says why not. */
        record Refusal(@NotNull String messageKey) implements Check {
        }
    }

    /** The checks {@link #refusal} answers by, which {@link #attempt} makes before it claims. */
    private static @NotNull Check check(
            @NotNull Player player,
            @NotNull Supplier<InvestigationManager> investigationManagerSupplier,
            @NotNull Supplier<InvestigationLifecycleSettings> investigationLifecycleConfigSupplier,
            @NotNull UUID investigationId) {
        UUID playerId = player.getUniqueId();
        if (!HomelandSecurityPermission.DETECTIVE.has(player)) {
            return Check.refused(MessageKeys.EMERGENCY_CLAIM_NOT_A_DETECTIVE);
        }
        Optional<Investigation<?, ?>> found = investigationManagerSupplier.get().getInvestigation(investigationId);
        if (found.isEmpty()) {
            return Check.refused(MessageKeys.EMERGENCY_CLAIM_INVESTIGATION_UNAVAILABLE);
        }
        Investigation<?, ?> investigation = found.orElseThrow();
        if (investigation.isDetective(playerId)) {
            return Check.refused(MessageKeys.EMERGENCY_CLAIM_ALREADY_DETECTIVE);
        }
        if (!investigation.status().isClaimable()) {
            return Check.refused(MessageKeys.EMERGENCY_CLAIM_CASE_TAKEN);
        }
        if (investigation.victim().uniqueIdentifier().equals(playerId) || investigation.isPerpetrator(playerId)) {
            return Check.refused(MessageKeys.EMERGENCY_CLAIM_INVOLVED);
        }
        if (atWorkloadLimit(investigationLifecycleConfigSupplier, investigationManagerSupplier, playerId)) {
            return Check.refused(MessageKeys.EMERGENCY_CLAIM_AT_LIMIT);
        }
        return new Check.Claimable(investigation);
    }

    private static @NotNull CompletableFuture<Result> refused(@NotNull String messageKey) {
        return CompletableFuture.completedFuture(new Result.Refused(messageKey));
    }

    /** A missing lifecycle config is not a reason to refuse work, so the limit simply does not apply. */
    private static boolean atWorkloadLimit(@NotNull Supplier<InvestigationLifecycleSettings> investigationLifecycleConfig,
            @NotNull Supplier<InvestigationManager> investigationManager, @NotNull UUID playerId) {
        try {
            var config = investigationLifecycleConfig.get();
            if (!config.isWorkloadLimitEnabled()) {
                return false;
            }
            long active = investigationManager.get()
                    .getInvestigationsByDetectiveUniqueIdentifier(playerId)
                    .stream()
                    .filter(investigation -> investigation.status().requiresActiveScene())
                    .count();

            return active >= config.maxActiveInvestigationsPerDetective();
        } catch (IllegalStateException notLoaded) {
            return false;
        }
    }

    private static void announce(@NotNull Player player, @NotNull UUID investigationId) {
        String reference = CaseReference.of(investigationId);

        // The file holds the label and the click is attached here: a click's command is a
        // position no placeholder can fill safely, so it is never written in messages.yml.
        Component open = Messages.withoutPrefix(MessageKeys.EMERGENCY_CLAIM_OPEN_LABEL)
                .clickEvent(ClickEvent.runCommand("/hs investigation open " + reference));

        Messages.send(player, MessageKeys.EMERGENCY_CLAIM_ASSIGNED,
                Messages.value("case", CaseReference.label(investigationId)),
                Messages.markup("open", open));
    }
}
