package net.democracycraft.homelandSecurity.internal.gameplay.investigation;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.engine.events.investigation.DetectiveAssignedEvent;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.util.CaseReference;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.democracycraft.homelandSecurity.internal.util.StyledLog;
import net.democracycraft.homelandSecurity.internal.util.message.MessageKeys;
import net.democracycraft.homelandSecurity.internal.util.message.Messages;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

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
            @NotNull HomelandSecurity plugin,
            @NotNull UUID investigationId) {
        Check check = check(player, plugin, investigationId);
        if (check.refusal() != null) {
            return refused(check.refusal());
        }
        UUID playerId = player.getUniqueId();
        Investigation<?, ?> investigation = check.claimable();

        // Checked again under the lock: the gap between deciding and claiming is exactly where two
        // detectives clicking at once would both win.
        CompletableFuture<Void> claim;
        synchronized (investigation) {
            if (investigation.isDetective(playerId) || !investigation.getStatus().isClaimable()) {
                return refused(MessageKeys.EMERGENCY_CLAIM_CASE_TAKEN);
            }
            claim = plugin.getInvestigationLifecycleService().claim(investigation, playerId);
        }

        new DetectiveAssignedEvent(player, investigation, player).callEvent();

        CompletableFuture<Result> result = new CompletableFuture<>();
        claim.whenComplete((_, failed) -> plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (failed != null) {
                StyledLog.error(plugin.getComponentLogger(), "Emergency",
                        "Failed to start investigation progress session: " + failed);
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
            @NotNull HomelandSecurity plugin,
            @NotNull UUID investigationId) {
        return Optional.ofNullable(check(player, plugin, investigationId).refusal());
    }

    /**
     * What the checks before a claim came to.
     *
     * @param claimable the case to claim, when nothing refused it
     * @param refusal   the key of the line saying why not, or {@code null} when the claim may go ahead
     */
    private record Check(@Nullable Investigation<?, ?> claimable, @Nullable String refusal) {

        static @NotNull Check refused(@NotNull String messageKey) {
            return new Check(null, messageKey);
        }
    }

    /** The checks {@link #refusal} answers by, which {@link #attempt} makes before it claims. */
    private static @NotNull Check check(
            @NotNull Player player,
            @NotNull HomelandSecurity plugin,
            @NotNull UUID investigationId) {
        UUID playerId = player.getUniqueId();
        if (!HomelandSecurityPermission.DETECTIVE.has(player)) {
            return Check.refused(MessageKeys.EMERGENCY_CLAIM_NOT_A_DETECTIVE);
        }
        Investigation<?, ?> investigation = plugin.getInvestigationManager().getInvestigation(investigationId);
        if (investigation == null) {
            return Check.refused(MessageKeys.EMERGENCY_CLAIM_INVESTIGATION_UNAVAILABLE);
        }
        if (investigation.isDetective(playerId)) {
            return Check.refused(MessageKeys.EMERGENCY_CLAIM_ALREADY_DETECTIVE);
        }
        if (!investigation.getStatus().isClaimable()) {
            return Check.refused(MessageKeys.EMERGENCY_CLAIM_CASE_TAKEN);
        }
        if (atWorkloadLimit(plugin, playerId)) {
            return Check.refused(MessageKeys.EMERGENCY_CLAIM_AT_LIMIT);
        }
        return new Check(investigation, null);
    }

    private static @NotNull CompletableFuture<Result> refused(@NotNull String messageKey) {
        return CompletableFuture.completedFuture(new Result.Refused(messageKey));
    }

    /** A missing lifecycle config is not a reason to refuse work, so the limit simply does not apply. */
    private static boolean atWorkloadLimit(@NotNull HomelandSecurity plugin, @NotNull UUID playerId) {
        try {
            var config = plugin.getInvestigationLifecycleConfig();
            if (!config.isWorkloadLimitEnabled()) {
                return false;
            }
            long active = plugin.getInvestigationManager()
                    .getInvestigationsByDetectiveUniqueIdentifier(playerId)
                    .stream()
                    .filter(investigation -> investigation.getStatus().requiresActiveScene())
                    .count();

            return active >= config.maxActiveInvestigationsPerDetective();
        } catch (IllegalStateException notLoaded) {
            return false;
        }
    }

    private static void announce(@NotNull Player player, @NotNull UUID investigationId) {
        String reference = CaseReference.of(investigationId);

        // The link is authored in messages.yml, click and all. Composed rather than bound because a
        // MiniMessage tag argument is literal: a bound reference inside <click:run_command:'...'>
        // would run the command with the placeholder's name. Safe to compose because a reference is
        // eight hex characters and a hyphen, which cannot be markup - see Messages#template.
        Component open = MiniMessageUtil.parseOrPlain(MiniMessageUtil.composeTemplate(
                Messages.template(MessageKeys.EMERGENCY_CLAIM_OPEN_LINK), Map.of("%case%", reference)));

        Messages.send(player, MessageKeys.EMERGENCY_CLAIM_ASSIGNED,
                Messages.value("case", reference),
                Messages.markup("open", open));
    }
}
