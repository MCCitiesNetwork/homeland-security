package com.minecraftcitiesnetwork.homelandsecurity.notification;

import org.bukkit.plugin.Plugin;
import java.util.function.Supplier;
import com.minecraftcitiesnetwork.homelandsecurity.api.notification.OfflineMessageService;
import org.jetbrains.annotations.NotNull;

/**
 * Delivers the officer broadcasts, inheriting delivery from {@link AbstractNotificationService}.
 * <p>
 * Only ever broadcasts, never the offline mailbox: an officer who was not on duty when somebody
 * became wanted does not need to read about it on their next login, and the wanted list is where
 * that question is answered properly.
 */
public class OfficerNotificationServiceImp extends AbstractNotificationService {

    public OfficerNotificationServiceImp(@NotNull Plugin plugin, @NotNull Supplier<OfflineMessageService> offlineMessageService) {
        super(plugin, offlineMessageService);
    }
}
