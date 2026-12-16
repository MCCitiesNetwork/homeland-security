package com.minecraftcitiesnetwork.homelandsecurity.notification;

import com.minecraftcitiesnetwork.homelandsecurity.api.notification.OfflineMessageService;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * {@link OfflineMessageService} used when no mail plugin is installed: messages for offline players
 * are dropped, which is the behaviour the notification pipeline had before mail was wired in.
 */
public class UnavailableOfflineMessageServiceImp implements OfflineMessageService {

    @Override
    public boolean isAvailable() {
        return false;
    }


    @Override
    public boolean send(@NotNull UUID recipientUniqueIdentifier, @NotNull Component message) {
        return false;
    }
}
