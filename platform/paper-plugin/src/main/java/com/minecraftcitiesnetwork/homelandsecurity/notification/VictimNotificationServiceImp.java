package com.minecraftcitiesnetwork.homelandsecurity.notification;

import org.bukkit.plugin.Plugin;
import java.util.function.Supplier;
import com.minecraftcitiesnetwork.homelandsecurity.api.notification.OfflineMessageService;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.Investigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.notification.VictimNotificationService;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Config-driven {@link VictimNotificationService}. Delivery, including the offline fallback, is
 * inherited from {@link AbstractNotificationService}; a blank template resolves to nothing and
 * nothing is sent, which is how a server turns the notification off.
 */
public class VictimNotificationServiceImp extends AbstractNotificationService implements VictimNotificationService {

    private final @NotNull Supplier<VictimNotificationSettings> victimNotificationConfig;

    public VictimNotificationServiceImp(@NotNull Plugin plugin, @NotNull Supplier<OfflineMessageService> offlineMessageService,
            @NotNull Supplier<VictimNotificationSettings> victimNotificationConfig) {
        super(plugin, offlineMessageService);
        this.victimNotificationConfig = victimNotificationConfig;
    }

    @Override
    public void notifyCaseSolved(
            @NotNull UUID victimUniqueIdentifier,
            @NotNull Investigation<?, ?> investigation,
            @NotNull List<String> perpetratorNames) {
        Optional<VictimNotificationSettings> loaded = config();
        if (loaded.isEmpty()) {
            return;
        }
        VictimNotificationSettings config = loaded.orElseThrow();

        Map<String, String> placeholders = investigation.placeholders();
        placeholders.put("%perpetrators%", String.join(", ", perpetratorNames));
        placeholders.put("%perpetrator_count%", String.valueOf(perpetratorNames.size()));

        // A case can be closed as solved without anyone being named, which is a different thing to
        // tell someone than a list of who did it.
        Optional<Component> template = perpetratorNames.isEmpty()
                ? config.getCaseSolvedNoPerpetratorNotification(placeholders)
                : config.getCaseSolvedNotification(placeholders);

        template.ifPresent(message -> notify(victimUniqueIdentifier, message));
    }

    private @NotNull Optional<VictimNotificationSettings> config() {
        try {
            return Optional.of(victimNotificationConfig.get());
        } catch (IllegalStateException notLoaded) {
            return Optional.empty();
        }
    }
}
