package net.democracycraft.homelandSecurity.internal.service;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.progress.InvestigationSection;
import net.democracycraft.homelandSecurity.api.service.DetectiveNotificationService;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.democracycraft.homelandSecurity.internal.data.config.notification.DetectiveNotificationConfig;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.UUID;

/**
 * Config-driven implementation of {@link DetectiveNotificationService}.
 * <p>
 * This layer only resolves templates from {@link DetectiveNotificationConfig} — delivery, including
 * the offline fallback, is inherited from {@link AbstractNotificationService}. A blank template
 * resolves to {@code null}, which the delivery layer drops, disabling that notification.
 * <p>
 * Safe to construct before configs are loaded: the config is fetched lazily at send time and
 * delivery is quietly skipped while it is unavailable.
 */
public class DetectiveNotificationServiceImp extends AbstractNotificationService implements DetectiveNotificationService {

    public DetectiveNotificationServiceImp(@NotNull HomelandSecurity plugin) {
        super(plugin);
    }

    @Override
    public void notifyDroppedForInactivity(@NotNull UUID detectiveId, @NotNull Investigation<?, ?> investigation, @NotNull String reason) {
        DetectiveNotificationConfig config = config();
        if (config == null) {
            return;
        }
        notify(detectiveId, config.getInactivityUnassignedNotification(placeholders(investigation, reason)));
    }

    @Override
    public void notifyInvestigationWentCold(@NotNull UUID detectiveId, @NotNull Investigation<?, ?> investigation, @NotNull String reason) {
        DetectiveNotificationConfig config = config();
        if (config == null) {
            return;
        }
        notify(detectiveId, config.getInvestigationColdNotification(placeholders(investigation, reason)));
    }

    @Override
    public void notifyAssignedByAdmin(@NotNull UUID detectiveId, @NotNull Investigation<?, ?> investigation) {
        DetectiveNotificationConfig config = config();
        if (config == null) {
            return;
        }
        notify(detectiveId, config.getAdminAssignedNotification(investigation.getPlaceholders()));
    }

    @Override
    public void notifyUnassignedByAdmin(@NotNull UUID detectiveId, @NotNull Investigation<?, ?> investigation) {
        DetectiveNotificationConfig config = config();
        if (config == null) {
            return;
        }
        notify(detectiveId, config.getAdminUnassignedNotification(investigation.getPlaceholders()));
    }

    @Override
    public void broadcastInvestigationAvailable(@NotNull Investigation<?, ?> investigation) {
        DetectiveNotificationConfig config = config();
        if (config == null) {
            return;
        }
        broadcast(
                HomelandSecurityPermission.DETECTIVE,
                config.getInvestigationAvailableNotification(investigation.getPlaceholders())
        );
    }

    @Override
    public void notifySectionUnlocked(@NotNull UUID detectiveId, @NotNull Investigation<?, ?> investigation, @NotNull InvestigationSection section, int progress) {
        DetectiveNotificationConfig config = config();
        if (config == null) {
            return;
        }

        Map<String, String> placeholders = investigation.getPlaceholders();
        placeholders.put("%section%", section.name());
        placeholders.put("%progress%", String.valueOf(progress));

        notify(detectiveId, config.getSectionUnlockedNotification(placeholders));
    }

    @Override
    public void notifyProgressAwarded(@NotNull UUID detectiveId, @NotNull Investigation<?, ?> investigation, int amount, int totalProgress, @NotNull String reason) {
        DetectiveNotificationConfig config = config();
        if (config == null) {
            return;
        }

        Map<String, String> placeholders = placeholders(investigation, reason);
        placeholders.put("%amount%", String.valueOf(amount));
        placeholders.put("%total%", String.valueOf(totalProgress));

        notify(detectiveId, config.getProgressAwardedNotification(placeholders));
    }

    private @NotNull Map<String, String> placeholders(@NotNull Investigation<?, ?> investigation, @NotNull String reason) {
        Map<String, String> placeholders = investigation.getPlaceholders();
        placeholders.put("%reason%", reason);
        return placeholders;
    }

    private @Nullable DetectiveNotificationConfig config() {
        try {
            return plugin.getDetectiveNotificationConfig();
        } catch (IllegalStateException notLoaded) {
            return null;
        }
    }
}