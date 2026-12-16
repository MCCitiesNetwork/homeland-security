package com.minecraftcitiesnetwork.homelandsecurity.notification;

import com.minecraftcitiesnetwork.homelandsecurity.jail.JailConfirmMenuSettings;
import org.bukkit.plugin.Plugin;
import com.minecraftcitiesnetwork.homelandsecurity.jail.JailMenuConfigProvider;
import java.util.function.Supplier;
import com.minecraftcitiesnetwork.homelandsecurity.api.notification.OfflineMessageService;
import com.minecraftcitiesnetwork.homelandsecurity.api.notification.JailNotificationService;
import com.minecraftcitiesnetwork.homelandsecurity.util.DurationUtil;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Config-driven implementation of {@link JailNotificationService}.
 * <p>
 * This layer only resolves templates from {@link JailNotificationSettings} — delivery, including the
 * offline fallback, is inherited from {@link AbstractNotificationService}. A blank template
 * resolves to nothing, and nothing is sent, disabling that notification.
 * <p>
 * Safe to construct before configs are loaded: the config is fetched lazily at send time and
 * delivery is quietly skipped while it is unavailable.
 */
public class JailNotificationServiceImp extends AbstractNotificationService implements JailNotificationService {

    private final @NotNull Supplier<JailMenuConfigProvider> jailMenuConfigProvider;
    private final @NotNull Supplier<JailNotificationSettings> jailNotificationConfig;

    public JailNotificationServiceImp(@NotNull Plugin plugin, @NotNull Supplier<OfflineMessageService> offlineMessageService,
            @NotNull Supplier<JailMenuConfigProvider> jailMenuConfigProvider, @NotNull Supplier<JailNotificationSettings> jailNotificationConfig) {
        super(plugin, offlineMessageService);
        this.jailMenuConfigProvider = jailMenuConfigProvider;
        this.jailNotificationConfig = jailNotificationConfig;
    }

    @Override
    public void notifyReleased(@NotNull UUID prisonerId, @NotNull String jailRegionIdentifier, @NotNull String reason) {
        Optional<JailNotificationSettings> loaded = config();
        if (loaded.isEmpty()) {
            return;
        }
        JailNotificationSettings config = loaded.orElseThrow();
        config.getReleasedNotification(Map.of(
                "%jail_name%", jailRegionIdentifier,
                "%reason%", reason
        ))
                .ifPresent(message -> notify(prisonerId, message));
    }

    @Override
    public void notifyBailPaid(@NotNull UUID prisonerId, @NotNull String payerName, @NotNull String amount, @NotNull String jailRegionIdentifier) {
        Optional<JailNotificationSettings> loaded = config();
        if (loaded.isEmpty()) {
            return;
        }
        JailNotificationSettings config = loaded.orElseThrow();
        config.getBailPaidNotification(Map.of(
                "%payer_name%", payerName,
                "%amount%", amount,
                "%jail_name%", jailRegionIdentifier
        ))
                .ifPresent(message -> notify(prisonerId, message));
    }

    @Override
    public void notifyExitBlocked(@NotNull Player prisoner, @NotNull PlayerTeleportEvent.TeleportCause cause, long remainingMs) {
        Optional<JailNotificationSettings> loaded = config();
        if (loaded.isEmpty()) {
            return;
        }
        JailNotificationSettings config = loaded.orElseThrow();
        config.getExitBlockedNotification(Map.of(
                "%cause%", cause.name(),
                "%remaining_time%", DurationUtil.format(remainingMs)
        ))
                .ifPresent(message -> notify(prisoner.getUniqueId(), message));
    }

    @Override
    public void notifyRemainingOnJoin(@NotNull Player prisoner, long remainingMs, @NotNull String jailRegionIdentifier) {
        Optional<JailNotificationSettings> loaded = config();
        if (loaded.isEmpty()) {
            return;
        }
        JailNotificationSettings config = loaded.orElseThrow();
        config.getRemainingOnJoinNotification(Map.of(
                "%remaining_time%", DurationUtil.format(remainingMs),
                "%jail_name%", jailRegionIdentifier
        ))
                .ifPresent(message -> notify(prisoner.getUniqueId(), message));
    }

    @Override
    public void notifyExitBypassed(@NotNull Player player, @NotNull PlayerTeleportEvent.TeleportCause cause) {
        Optional<JailNotificationSettings> loaded = config();
        if (loaded.isEmpty()) {
            return;
        }
        JailNotificationSettings config = loaded.orElseThrow();
        config.getExitBypassedNotification(Map.of(
                "%cause%", cause.name()
        ))
                .ifPresent(message -> notify(player.getUniqueId(), message));
    }

    @Override
    public void notifyAlreadyJailed(@NotNull Player officer, @NotNull String targetName) {
        Optional<JailNotificationSettings> loaded = config();
        if (loaded.isEmpty()) {
            return;
        }
        JailNotificationSettings config = loaded.orElseThrow();
        config.getAlreadyJailedNotification(Map.of(
                "%player_name%", targetName
        ))
                .ifPresent(message -> notify(officer.getUniqueId(), message));
    }

    @Override
    public void notifySentenceReduced(@NotNull Player prisoner, long reducedMs, long remainingMs, @NotNull Material block) {
        Optional<JailNotificationSettings> loaded = config();
        if (loaded.isEmpty()) {
            return;
        }
        JailNotificationSettings config = loaded.orElseThrow();
        config.getSentenceReducedNotification(Map.of(
                "%reduced_time%", DurationUtil.format(reducedMs),
                "%remaining_time%", DurationUtil.format(remainingMs),
                "%block%", block.name()
        ))
                .ifPresent(message -> notifyActionBar(prisoner.getUniqueId(), message));
    }

    @Override
    public void notifyProcessingRights(@NotNull UUID suspectId, @NotNull List<String> reasons, @NotNull String officerName) {
        Optional<JailNotificationSettings> loaded = config();
        if (loaded.isEmpty()) {
            return;
        }
        JailNotificationSettings config = loaded.orElseThrow();
        config.getProcessingRightsNotification(Map.of(
                "%reasons%", joinReasons(reasons),
                "%officer_name%", officerName
        ))
                .ifPresent(message -> notify(suspectId, message));
    }

    /**
     * The same reading of a charge list the jail confirm dialog shows the officer - its
     * configured separator and empty-list text - so the suspect and the officer are told the
     * same story in the same words.
     */
    private @NotNull String joinReasons(@NotNull List<String> reasons) {
        try {
            return jailMenuConfigProvider.get().jailConfirmMenuConfig().formatWantedReasons(reasons);
        } catch (IllegalStateException notLoadedYet) {
            // The fallbacks read fine while configs are still booting.
            return reasons.isEmpty() ? JailConfirmMenuSettings.DEFAULT_REASONS_EMPTY
                    : String.join(JailConfirmMenuSettings.DEFAULT_REASONS_SEPARATOR, reasons);
        }
    }

    @Override
    public void notifyBelongingsConfiscated(@NotNull Player prisoner, int itemCount) {
        Optional<JailNotificationSettings> loaded = config();
        if (loaded.isEmpty()) {
            return;
        }
        JailNotificationSettings config = loaded.orElseThrow();
        config.getBelongingsConfiscatedNotification(Map.of(
                "%item_count%", String.valueOf(itemCount)
        ))
                .ifPresent(message -> notify(prisoner.getUniqueId(), message));
    }

    @Override
    public void notifyBelongingsReturned(@NotNull Player prisoner, int itemCount) {
        Optional<JailNotificationSettings> loaded = config();
        if (loaded.isEmpty()) {
            return;
        }
        JailNotificationSettings config = loaded.orElseThrow();
        config.getBelongingsReturnedNotification(Map.of(
                "%item_count%", String.valueOf(itemCount)
        ))
                .ifPresent(message -> notify(prisoner.getUniqueId(), message));
    }

    @Override
    public void notifyBelongingsForfeited(@NotNull Player prisoner, int itemCount) {
        Optional<JailNotificationSettings> loaded = config();
        if (loaded.isEmpty()) {
            return;
        }
        JailNotificationSettings config = loaded.orElseThrow();
        config.getBelongingsForfeitedNotification(Map.of(
                "%item_count%", String.valueOf(itemCount)
        ))
                .ifPresent(message -> notify(prisoner.getUniqueId(), message));
    }

    @Override
    public void notifyBelongingsHeld(@NotNull Player prisoner) {
        Optional<JailNotificationSettings> loaded = config();
        if (loaded.isEmpty()) {
            return;
        }
        JailNotificationSettings config = loaded.orElseThrow();
        config.getBelongingsHeldNotification(Map.of())
                .ifPresent(message -> notify(prisoner.getUniqueId(), message));
    }

    @Override
    public void notifyJailPropertyPickupBlocked(@NotNull Player player) {
        Optional<JailNotificationSettings> loaded = config();
        if (loaded.isEmpty()) {
            return;
        }
        JailNotificationSettings config = loaded.orElseThrow();
        config.getJailPropertyPickupBlockedNotification(Map.of())
                .ifPresent(message -> notifyActionBar(player.getUniqueId(), message));
    }

    @Override
    public void notifyJailPropertyDepositBlocked(@NotNull Player prisoner) {
        Optional<JailNotificationSettings> loaded = config();
        if (loaded.isEmpty()) {
            return;
        }
        JailNotificationSettings config = loaded.orElseThrow();
        config.getJailPropertyDepositBlockedNotification(Map.of())
                .ifPresent(message -> notify(prisoner.getUniqueId(), message));
    }

    private @NotNull Optional<JailNotificationSettings> config() {
        try {
            return Optional.of(jailNotificationConfig.get());
        } catch (IllegalStateException notLoaded) {
            return Optional.empty();
        }
    }
}
