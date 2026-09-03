package net.democracycraft.homelandSecurity.internal.service;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.service.VictimNotificationService;
import net.democracycraft.homelandSecurity.internal.data.config.notification.VictimNotificationConfig;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Config-driven {@link VictimNotificationService}. Delivery, including the offline fallback, is
 * inherited from {@link AbstractNotificationService}; a blank template resolves to null and is
 * dropped, which is how a server turns the notification off.
 */
public class VictimNotificationServiceImp extends AbstractNotificationService implements VictimNotificationService {

    public VictimNotificationServiceImp(@NotNull HomelandSecurity plugin) {
        super(plugin);
    }

    @Override
    public void notifyCaseSolved(
            @NotNull UUID victimUniqueIdentifier,
            @NotNull Investigation<?, ?> investigation,
            @NotNull List<String> perpetratorNames) {
        VictimNotificationConfig config = config();
        if (config == null) {
            return;
        }

        Map<String, String> placeholders = investigation.getPlaceholders();
        placeholders.put("%perpetrators%", String.join(", ", perpetratorNames));
        placeholders.put("%perpetrator_count%", String.valueOf(perpetratorNames.size()));

        // A case can be closed as solved without anyone being named, which is a different thing to
        // tell someone than a list of who did it.
        Component message = perpetratorNames.isEmpty()
                ? config.getCaseSolvedNoPerpetratorNotification(placeholders)
                : config.getCaseSolvedNotification(placeholders);

        notify(victimUniqueIdentifier, message);
    }

    private @Nullable VictimNotificationConfig config() {
        try {
            return plugin.getVictimNotificationConfig();
        } catch (IllegalStateException notLoaded) {
            return null;
        }
    }
}
