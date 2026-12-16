package com.minecraftcitiesnetwork.homelandsecurity.api.notification;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.Investigation;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.UUID;

/**
 * Tells a victim what happened to their own case.
 * <p>
 * Everything else this plugin sends is addressed to someone doing police work. This is the one
 * audience that is not: the person the case is about, who until now was told nothing at all - the
 * investigation into their death opened, ran and closed without them ever hearing.
 */
public interface VictimNotificationService {

    /**
     * Tells a victim their case was closed as solved.
     * <p>
     * Sent once, when the case is closed. The victim is usually offline - they were killed, and may
     * well have logged off - so this generally reaches them through
     * {@link OfflineMessageService} rather than directly.
     *
     * @param victimUniqueIdentifier the player the case was about
     * @param investigation          the case that closed
     * @param perpetratorNames       who was held responsible, in the order they should be read;
     *                               empty when the case closed with nobody named
     */
    void notifyCaseSolved(
            @NotNull UUID victimUniqueIdentifier,
            @NotNull Investigation<?, ?> investigation,
            @NotNull List<String> perpetratorNames);
}
