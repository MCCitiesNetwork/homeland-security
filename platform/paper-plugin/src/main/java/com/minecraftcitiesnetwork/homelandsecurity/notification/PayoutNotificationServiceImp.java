package com.minecraftcitiesnetwork.homelandsecurity.notification;

import org.bukkit.plugin.Plugin;
import java.util.function.Supplier;
import com.minecraftcitiesnetwork.homelandsecurity.api.notification.OfflineMessageService;
import org.jetbrains.annotations.NotNull;

/**
 * Delivers payout lines, inheriting the offline mailbox fallback from
 * {@link AbstractNotificationService}.
 * <p>
 * Worth the fallback: a case can be solved by one detective while another who worked it is logged
 * off, and their pay arriving unexplained is exactly what these messages exist to prevent.
 */
public class PayoutNotificationServiceImp extends AbstractNotificationService {

    public PayoutNotificationServiceImp(@NotNull Plugin plugin, @NotNull Supplier<OfflineMessageService> offlineMessageService) {
        super(plugin, offlineMessageService);
    }
}
