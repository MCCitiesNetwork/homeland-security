package net.democracycraft.homelandSecurity.api.service;

import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.progress.InvestigationSection;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * Sends gameplay notifications to detectives about the investigations they hold.
 * <p>
 * Delivery semantics (online direct, offline fallback, {@code null} dropped) are inherited from
 * {@link NotificationService}. Every message template lives in the detective notifications config;
 * leaving a template blank disables that notification.
 */
public interface DetectiveNotificationService extends NotificationService {

    /**
     * Tells a detective they were dropped from an investigation because they held it for too long.
     *
     * @param detectiveId   the dropped detective
     * @param investigation the investigation they were dropped from
     * @param reason        human readable reason, resolved into the {@code %reason%} placeholder
     */
    void notifyDroppedForInactivity(@NotNull UUID detectiveId, @NotNull Investigation<?, ?> investigation, @NotNull String reason);

    /**
     * Tells a detective one of their investigations has gone cold.
     *
     * @param detectiveId   the detective on the case
     * @param investigation the investigation that went cold
     * @param reason        human-readable reason, resolved into the {@code %reason%} placeholder
     */
    void notifyInvestigationWentCold(@NotNull UUID detectiveId, @NotNull Investigation<?, ?> investigation, @NotNull String reason);

    /**
     * Tells a player an admin assigned them to an investigation.
     *
     * @param detectiveId   the assigned player
     * @param investigation the investigation they were assigned to
     */
    void notifyAssignedByAdmin(@NotNull UUID detectiveId, @NotNull Investigation<?, ?> investigation);

    /**
     * Tells a player an admin removed them from an investigation.
     *
     * @param detectiveId   the removed player
     * @param investigation the investigation they were removed from
     */
    void notifyUnassignedByAdmin(@NotNull UUID detectiveId, @NotNull Investigation<?, ?> investigation);

    /**
     * Announces to every online detective that an investigation has returned to the emergency queue
     * and can be claimed again. Broadcast only — there is no offline delivery for announcements.
     *
     * @param investigation the investigation that became available
     */
    void broadcastInvestigationAvailable(@NotNull Investigation<?, ?> investigation);

    /**
     * Tells a detective their progress unlocked a new section of an investigation.
     *
     * @param detectiveId   the detective who unlocked the section
     * @param investigation the investigation the section belongs to
     * @param section       the section that was unlocked
     * @param progress      the detective's progress at the moment of to unlock
     */
    void notifySectionUnlocked(@NotNull UUID detectiveId, @NotNull Investigation<?, ?> investigation, @NotNull InvestigationSection section, int progress);

    /**
     * Notifies a detective that they earned investigation progress.
     *
     * @param detectiveId   the detective who earned the progress
     * @param investigation the investigation the progress belongs to
     * @param amount        the points earned by this action
     * @param totalProgress the detective's progress after the award
     * @param reason        a player-facing description of what earned the points
     */
    void notifyProgressAwarded(@NotNull UUID detectiveId, @NotNull Investigation<?, ?> investigation, int amount, int totalProgress, @NotNull String reason);
}