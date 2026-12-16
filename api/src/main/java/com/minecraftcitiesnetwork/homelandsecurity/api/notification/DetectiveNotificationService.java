package com.minecraftcitiesnetwork.homelandsecurity.api.notification;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.Investigation;
import net.kyori.adventure.text.Component;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.progress.InvestigationSection;
import org.jetbrains.annotations.NotNull;

import java.util.List;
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
     * Tells a detective which sections of an investigation their progress just unlocked.
     *
     * <p>Takes the whole batch rather than one section at a time, and is sent once per award. A
     * single analysis is worth 60 points against thresholds 15 apart, so awarding it used to open
     * two or three sections at once and say so on two or three consecutive lines - the shape that
     * made unlocks read as spam rather than as news.
     *
     * @param detectiveId   the detective who unlocked them
     * @param investigation the investigation the sections belong to
     * @param sections      every section the award unlocked, in threshold order; never empty
     * @param progress      the detective's progress at the moment of the unlock
     */
    void notifySectionsUnlocked(
            @NotNull UUID detectiveId,
            @NotNull Investigation<?, ?> investigation,
            @NotNull List<InvestigationSection> sections,
            int progress);

    /**
     * Tells a detective their current step changed, which is the moment the action bar starts
     * saying something new.
     * <p>
     * The action bar narrates continuously and is easy to miss changing; this is the one line, with
     * a sound, that makes the change noticeable. Per-award progress is deliberately not announced
     * this way - the bar already shows it climbing.
     *
     * @param detectiveId   the detective whose step moved
     * @param investigation the case the steps belong to
     * @param stepKey       the new step's stable key, which the config matches on to decide whether
     *                      this step's line carries a link
     * @param stepName      the new step's configured name
     * @param previousName  the step they were on
     */
    void notifyStepChanged(
            @NotNull UUID detectiveId,
            @NotNull Investigation<?, ?> investigation,
            @NotNull String stepKey,
            @NotNull Component stepName,
            @NotNull Component previousName);

    /**
     * Tells a detective that the step they were on was the last one: every step is done.
     *
     * @param detectiveId   the detective whose steps are all done
     * @param investigation the case the steps belong to
     * @param previousName  the step they were on
     */
    void notifyAllStepsComplete(
            @NotNull UUID detectiveId,
            @NotNull Investigation<?, ?> investigation,
            @NotNull Component previousName);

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