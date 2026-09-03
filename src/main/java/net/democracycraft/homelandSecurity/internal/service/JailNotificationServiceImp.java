package net.democracycraft.homelandSecurity.internal.service;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.service.JailNotificationService;
import net.democracycraft.homelandSecurity.internal.data.config.notification.JailNotificationConfig;
import net.democracycraft.homelandSecurity.internal.util.DurationUtil;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Config-driven implementation of {@link JailNotificationService}.
 * <p>
 * This layer only resolves templates from {@link JailNotificationConfig} — delivery, including the
 * offline fallback, is inherited from {@link AbstractNotificationService}. A blank template
 * resolves to {@code null}, which the delivery layer drops, disabling that notification.
 * <p>
 * Safe to construct before configs are loaded: the config is fetched lazily at send time and
 * delivery is quietly skipped while it is unavailable.
 */
public class JailNotificationServiceImp extends AbstractNotificationService implements JailNotificationService {

    public JailNotificationServiceImp(@NotNull HomelandSecurity plugin) {
        super(plugin);
    }

    @Override
    public void notifyReleased(@NotNull UUID prisonerId, @NotNull String jailRegionIdentifier, @NotNull String reason) {
        JailNotificationConfig config = config();
        if (config == null) {
            return;
        }
        notify(prisonerId, config.getReleasedNotification(Map.of(
                "%jail_name%", jailRegionIdentifier,
                "%reason%", reason
        )));
    }

    @Override
    public void notifyBailPaid(@NotNull UUID prisonerId, @NotNull String payerName, @NotNull String amount, @NotNull String jailRegionIdentifier) {
        JailNotificationConfig config = config();
        if (config == null) {
            return;
        }
        notify(prisonerId, config.getBailPaidNotification(Map.of(
                "%payer_name%", payerName,
                "%amount%", amount,
                "%jail_name%", jailRegionIdentifier
        )));
    }

    @Override
    public void notifyExitBlocked(@NotNull Player prisoner, @NotNull PlayerTeleportEvent.TeleportCause cause, long remainingMs) {
        JailNotificationConfig config = config();
        if (config == null) {
            return;
        }
        notify(prisoner.getUniqueId(), config.getExitBlockedNotification(Map.of(
                "%cause%", cause.name(),
                "%remaining_time%", DurationUtil.format(remainingMs)
        )));
    }

    @Override
    public void notifyRemainingOnJoin(@NotNull Player prisoner, long remainingMs, @NotNull String jailRegionIdentifier) {
        JailNotificationConfig config = config();
        if (config == null) {
            return;
        }
        notify(prisoner.getUniqueId(), config.getRemainingOnJoinNotification(Map.of(
                "%remaining_time%", DurationUtil.format(remainingMs),
                "%jail_name%", jailRegionIdentifier
        )));
    }

    @Override
    public void notifyExitBypassed(@NotNull Player player, @NotNull PlayerTeleportEvent.TeleportCause cause) {
        JailNotificationConfig config = config();
        if (config == null) {
            return;
        }
        notify(player.getUniqueId(), config.getExitBypassedNotification(Map.of(
                "%cause%", cause.name()
        )));
    }

    @Override
    public void notifyAlreadyJailed(@NotNull Player officer, @NotNull String targetName) {
        JailNotificationConfig config = config();
        if (config == null) {
            return;
        }
        notify(officer.getUniqueId(), config.getAlreadyJailedNotification(Map.of(
                "%player_name%", targetName
        )));
    }

    @Override
    public void notifySentenceReduced(@NotNull Player prisoner, long reducedMs, long remainingMs, @NotNull Material block) {
        JailNotificationConfig config = config();
        if (config == null) {
            return;
        }
        notifyActionBar(prisoner.getUniqueId(), config.getSentenceReducedNotification(Map.of(
                "%reduced_time%", DurationUtil.format(reducedMs),
                "%remaining_time%", DurationUtil.format(remainingMs),
                "%block%", block.name()
        )));
    }

    @Override
    public void notifyProcessingRights(@NotNull UUID suspectId, @NotNull List<String> reasons, @NotNull String officerName) {
        JailNotificationConfig config = config();
        if (config == null) {
            return;
        }
        notify(suspectId, config.getProcessingRightsNotification(Map.of(
                "%reasons%", joinReasons(reasons),
                "%officer_name%", officerName
        )));
    }

    /**
     * The same reading of a charge list the jail confirm dialog shows the officer - its
     * configured separator and empty-list text - so the suspect and the officer are told the
     * same story in the same words.
     */
    private @NotNull String joinReasons(@NotNull List<String> reasons) {
        String separator = ", ";
        String empty = "no outstanding reports";
        try {
            var confirmConfig = plugin.getJailMenuConfigProvider().getJailConfirmMenuConfig();
            String configuredSeparator = confirmConfig.getWantedReasonsSeparator();
            String configuredEmpty = confirmConfig.getWantedReasonsEmpty();
            if (configuredSeparator != null && !configuredSeparator.isBlank()) {
                separator = configuredSeparator;
            }
            if (configuredEmpty != null && !configuredEmpty.isBlank()) {
                empty = configuredEmpty;
            }
        } catch (IllegalStateException notLoadedYet) {
            // The fallbacks read fine while configs are still booting.
        }
        return reasons.isEmpty() ? empty : String.join(separator, reasons);
    }

    @Override
    public void notifyBelongingsConfiscated(@NotNull Player prisoner, int itemCount) {
        JailNotificationConfig config = config();
        if (config == null) {
            return;
        }
        notify(prisoner.getUniqueId(), config.getBelongingsConfiscatedNotification(Map.of(
                "%item_count%", String.valueOf(itemCount)
        )));
    }

    @Override
    public void notifyBelongingsReturned(@NotNull Player prisoner, int itemCount) {
        JailNotificationConfig config = config();
        if (config == null) {
            return;
        }
        notify(prisoner.getUniqueId(), config.getBelongingsReturnedNotification(Map.of(
                "%item_count%", String.valueOf(itemCount)
        )));
    }

    @Override
    public void notifyBelongingsForfeited(@NotNull Player prisoner, int itemCount) {
        JailNotificationConfig config = config();
        if (config == null) {
            return;
        }
        notify(prisoner.getUniqueId(), config.getBelongingsForfeitedNotification(Map.of(
                "%item_count%", String.valueOf(itemCount)
        )));
    }

    @Override
    public void notifyBelongingsHeld(@NotNull Player prisoner) {
        JailNotificationConfig config = config();
        if (config == null) {
            return;
        }
        notify(prisoner.getUniqueId(), config.getBelongingsHeldNotification(Map.of()));
    }

    @Override
    public void notifyJailPropertyPickupBlocked(@NotNull Player player) {
        JailNotificationConfig config = config();
        if (config == null) {
            return;
        }
        notifyActionBar(player.getUniqueId(), config.getJailPropertyPickupBlockedNotification(Map.of()));
    }

    @Override
    public void notifyJailPropertyDepositBlocked(@NotNull Player prisoner) {
        JailNotificationConfig config = config();
        if (config == null) {
            return;
        }
        notify(prisoner.getUniqueId(), config.getJailPropertyDepositBlockedNotification(Map.of()));
    }

    private @Nullable JailNotificationConfig config() {
        try {
            return plugin.getJailNotificationConfig();
        } catch (IllegalStateException notLoaded) {
            return null;
        }
    }
}
