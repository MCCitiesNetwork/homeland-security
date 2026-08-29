package net.democracycraft.homelandSecurity.api.service;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * Sends jail-related notifications to prisoners and officers.
 * <p>
 * Delivery semantics (online direct, offline fallback, {@code null} dropped) are inherited from
 * {@link NotificationService}. Every message template lives in the jailing config; leaving a
 * template blank disables that notification.
 */
public interface JailNotificationService extends NotificationService {

    /**
     * Tells a prisoner their sentence has been served and they are free to go.
     *
     * @param prisonerId           the released prisoner
     * @param jailRegionIdentifier the region they served in
     * @param reason               the sentencing reason, resolved into {@code %reason%}
     */
    void notifyReleased(@NotNull UUID prisonerId, @NotNull String jailRegionIdentifier, @NotNull String reason);

    /**
     * Tells a prisoner that somebody paid their bail and they walk free.
     *
     * @param prisonerId           the freed prisoner
     * @param payerName            who paid, resolved into {@code %payer_name%}
     * @param amount               the price paid, already formatted with the currency symbol
     * @param jailRegionIdentifier the region they were held in
     */
    void notifyBailPaid(@NotNull UUID prisonerId, @NotNull String payerName, @NotNull String amount, @NotNull String jailRegionIdentifier);

    /**
     * Tells a prisoner their escape attempt was blocked.
     *
     * @param prisoner    the prisoner whose teleport was canceled
     * @param cause       the teleport cause that was blocked, resolved into {@code %cause%}
     * @param remainingMs their remaining sentence, resolved into {@code %remaining_time%}
     */
    void notifyExitBlocked(@NotNull Player prisoner, @NotNull PlayerTeleportEvent.TeleportCause cause, long remainingMs);

    /**
     * Tells a rejoining prisoner their sentence has resumed and how much remains.
     *
     * @param prisoner             the prisoner who rejoined
     * @param remainingMs          their remaining sentence, resolved into {@code %remaining_time%}
     * @param jailRegionIdentifier the region they are serving in
     */
    void notifyRemainingOnJoin(@NotNull Player prisoner, long remainingMs, @NotNull String jailRegionIdentifier);

    /**
     * Tells a player they left a jail through their bypass permission, so accidental bypasses
     * are visible to the staff member using them.
     *
     * @param player the bypassing player
     * @param cause  the teleport cause that was bypassed, resolved into {@code %cause%}
     */
    void notifyExitBypassed(@NotNull Player player, @NotNull PlayerTeleportEvent.TeleportCause cause);

    /**
     * Tells an officer their target is already serving a sentence and cannot be re-jailed.
     *
     * @param officer    the officer attempting the jailing
     * @param targetName the already-jailed target's name, resolved into {@code %player_name%}
     */
    void notifyAlreadyJailed(@NotNull Player officer, @NotNull String targetName);

    /**
     * Tells a prisoner that mining a jail-mine block reduced their sentence.
     *
     * @param prisoner    the mining prisoner
     * @param reducedMs   the reduction earned, resolved into {@code %reduced_time%}
     * @param remainingMs their remaining sentence after the credit, resolved into {@code %remaining_time%}
     * @param block       the mined block type, resolved into {@code %block%}
     */
    void notifySentenceReduced(@NotNull Player prisoner, long reducedMs, long remainingMs, @NotNull Material block);
}
