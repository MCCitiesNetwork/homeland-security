package net.democracycraft.homelandSecurity.internal.service;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import org.jetbrains.annotations.NotNull;

/**
 * Delivers payout lines, inheriting the offline mailbox fallback from
 * {@link AbstractNotificationService}.
 * <p>
 * Worth the fallback: a case can be solved by one detective while another who worked it is logged
 * off, and their pay arriving unexplained is exactly what these messages exist to prevent.
 */
public class PayoutNotificationServiceImp extends AbstractNotificationService {

    public PayoutNotificationServiceImp(@NotNull HomelandSecurity plugin) {
        super(plugin);
    }
}
