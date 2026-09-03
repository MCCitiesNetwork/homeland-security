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

    /**
     * Assigns the player as detective if every rule allows it, telling them why not when one does
     * not.
     *
     * @param onClaimed run on the main thread once the case is theirs, for a screen that wants to
     *                  redraw around the change
     */
    public static void attempt(
            @NotNull Player player,
            @NotNull HomelandSecurity plugin,
            @NotNull UUID investigationId,
            @Nullable Runnable onClaimed) {
        UUID playerId = player.getUniqueId();

        if (!HomelandSecurityPermission.DETECTIVE.has(player)) {
            refuse(player, MessageKeys.EMERGENCY_CLAIM_NOT_A_DETECTIVE);
            return;
        }

        Investigation<?, ?> investigation = plugin.getInvestigationManager().getInvestigation(investigationId);
        if (investigation == null) {
            refuse(player, MessageKeys.EMERGENCY_CLAIM_INVESTIGATION_UNAVAILABLE);
            return;
        }
        if (investigation.isDetective(playerId)) {
            refuse(player, MessageKeys.EMERGENCY_CLAIM_ALREADY_DETECTIVE);
            return;
        }
        if (!investigation.getStatus().isClaimable()) {
            refuse(player, MessageKeys.EMERGENCY_CLAIM_CASE_TAKEN);
            return;
        }
        if (atWorkloadLimit(plugin, playerId)) {
            refuse(player, MessageKeys.EMERGENCY_CLAIM_AT_LIMIT);
            return;
        }

        // Checked again under the lock: the gap between deciding and claiming is exactly where two
        // detectives clicking at once would both win.
        CompletableFuture<Void> claim;
        synchronized (investigation) {
            if (investigation.isDetective(playerId) || !investigation.getStatus().isClaimable()) {
                refuse(player, MessageKeys.EMERGENCY_CLAIM_CASE_TAKEN);
                return;
            }
            claim = plugin.getInvestigationLifecycleService().claim(investigation, playerId);
        }

        new DetectiveAssignedEvent(player, investigation, player).callEvent();

        claim.thenAccept(unused -> plugin.getServer().getScheduler().runTask(plugin, () -> {
            announce(player, investigationId);
            if (onClaimed != null) {
                onClaimed.run();
            }
        })).exceptionally(failed -> {
            StyledLog.error(plugin.getComponentLogger(), "Emergency",
                    "Failed to start investigation progress session: " + failed);
            plugin.getServer().getScheduler().runTask(plugin, () ->
                    Messages.send(player, MessageKeys.EMERGENCY_CLAIM_PROGRESS_TRACKING_FAILED));
            return null;
        });
    }

    /**
     * Turns the claim down.
     * <p>
     * The screen goes first, then the reason. Every caller is a dialog, and a dialog covers the
     * chat box - refusing underneath one left the detective looking at a row that had visibly done
     * nothing, with the explanation hidden behind the screen they were still staring at.
     */
    private static void refuse(@NotNull Player player, @NotNull String messageKey) {
        player.closeDialog();
        Messages.send(player, messageKey);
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

            return active >= config.getMaxActiveInvestigationsPerDetective();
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
