package com.minecraftcitiesnetwork.homelandsecurity.investigation;

import java.util.function.Supplier;
import com.minecraftcitiesnetwork.homelandsecurity.api.notification.DetectiveNotificationService;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationStatusChangeEvent;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.Investigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationStatus;
import com.minecraftcitiesnetwork.homelandsecurity.api.permission.HomelandSecurityPermission;
import com.minecraftcitiesnetwork.homelandsecurity.notification.DetectiveNotificationSettings;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;

/**
 * Tells every detective on duty that a crime has been reported.
 * <p>
 * Only a case arriving for the first time, which is what {@code NOT_REPORTED -> REPORTED} means. A
 * case reaching REPORTED from OPEN is one a detective gave up on, and the lifecycle service already
 * announces that as available - listening on the destination status alone would say both things
 * about the same case.
 */
public final class NewCaseBroadcastListener implements Listener {

    private final @NotNull Supplier<DetectiveNotificationService> detectiveNotificationService;
    private final @NotNull Supplier<DetectiveNotificationSettings> detectiveNotificationConfig;

    public NewCaseBroadcastListener(@NotNull Supplier<DetectiveNotificationService> detectiveNotificationService,
            @NotNull Supplier<DetectiveNotificationSettings> detectiveNotificationConfig) {
        this.detectiveNotificationService = detectiveNotificationService;
        this.detectiveNotificationConfig = detectiveNotificationConfig;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onInvestigationStatusChange(@NotNull InvestigationStatusChangeEvent event) {
        if (event.newStatus() != InvestigationStatus.REPORTED
                || event.oldStatus() != InvestigationStatus.NOT_REPORTED) {
            return;
        }

        Optional<DetectiveNotificationSettings> loaded = config();
        if (loaded.isEmpty()) {
            return;
        }
        DetectiveNotificationSettings config = loaded.orElseThrow();

        Investigation<?, ?> investigation = event.investigation();

        config.getInvestigationReportedNotification(
                        investigation.placeholders(), config.openCaseLinkMiniMessage())
                .ifPresent(message -> detectiveNotificationService.get().broadcast(
                        HomelandSecurityPermission.DETECTIVE, message));
    }

    private @NotNull Optional<DetectiveNotificationSettings> config() {
        try {
            return Optional.of(detectiveNotificationConfig.get());
        } catch (IllegalStateException notLoaded) {
            return Optional.empty();
        }
    }
}
