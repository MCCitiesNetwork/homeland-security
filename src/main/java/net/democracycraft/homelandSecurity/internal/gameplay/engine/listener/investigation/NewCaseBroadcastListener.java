package net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.investigation;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.engine.events.investigation.InvestigationStatusChangeEvent;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.InvestigationStatus;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.democracycraft.homelandSecurity.internal.data.config.notification.DetectiveNotificationConfig;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;

/**
 * Tells every detective on duty that a crime has been reported.
 * <p>
 * Only a case arriving for the first time, which is what {@code NOT_REPORTED -> REPORTED} means. A
 * case reaching REPORTED from OPEN is one a detective gave up on, and the lifecycle service already
 * announces that as available - listening on the destination status alone would say both things
 * about the same case.
 */
public class NewCaseBroadcastListener implements Listener {

    private final HomelandSecurity plugin;

    public NewCaseBroadcastListener(@NotNull HomelandSecurity plugin) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onInvestigationStatusChange(@NotNull InvestigationStatusChangeEvent event) {
        if (event.getNewStatus() != InvestigationStatus.REPORTED
                || event.getOldStatus() != InvestigationStatus.NOT_REPORTED) {
            return;
        }

        DetectiveNotificationConfig config = config();
        if (config == null) {
            return;
        }

        Investigation<?, ?> investigation = event.getInvestigation();

        plugin.getDetectiveNotificationService().broadcast(
                HomelandSecurityPermission.DETECTIVE,
                config.getInvestigationReportedNotification(
                        investigation.getPlaceholders(), config.getOpenCaseLinkMiniMessage()));
    }

    private @Nullable DetectiveNotificationConfig config() {
        try {
            return plugin.getDetectiveNotificationConfig();
        } catch (IllegalStateException notLoaded) {
            return null;
        }
    }
}
