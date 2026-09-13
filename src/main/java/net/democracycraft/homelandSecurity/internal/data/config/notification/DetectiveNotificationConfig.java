package net.democracycraft.homelandSecurity.internal.data.config.notification;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;

/**
 * Message templates for detective notifications.
 * <p>
 * Every template is a MiniMessage string resolved with the investigation's placeholder map
 * ({@code %investigation_title%}, {@code %investigation_id%}, {@code %investigation_status%},
 * {@code %clue_count%}, {@code %crime_world%}, {@code %crime_x/y/z%}, …) plus {@code %reason%}
 * where noted. A blank or missing template disables that notification entirely: the getters
 * return {@code null} and the notification service skips delivery.
 */
@ConfigSerializable
public record DetectiveNotificationConfig(
        @Setting("inactivity-unassigned-minimessage") String inactivityUnassignedMiniMessage,
        @Setting("investigation-cold-minimessage") String investigationColdMiniMessage,
        @Setting("investigation-available-minimessage") String investigationAvailableMiniMessage,
        @Setting("investigation-reported-minimessage") String investigationReportedMiniMessage,
        @Setting("admin-assigned-minimessage") String adminAssignedMiniMessage,
        @Setting("admin-unassigned-minimessage") String adminUnassignedMiniMessage,
        @Setting("section-unlocked-minimessage") String sectionUnlockedMiniMessage,
        @Setting("step-changed-minimessage") String stepChangedMiniMessage,
        @Setting("step-changed-sound") String stepChangedSound,
        @Setting("step-changed-sound-volume") double stepChangedSoundVolume,
        @Setting("step-changed-sound-pitch") double stepChangedSoundPitch,
        @Setting("all-steps-complete-minimessage") String allStepsCompleteMiniMessage,
        @Setting("open-case-link-minimessage") String openCaseLinkMiniMessage,
        @Setting("open-case-link-steps") List<String> openCaseLinkSteps,
        @Setting("progress-awarded-minimessage") String progressAwardedMiniMessage
) {

    public DetectiveNotificationConfig {
        openCaseLinkSteps = openCaseLinkSteps == null ? List.of() : List.copyOf(openCaseLinkSteps);
    }

    /**
     * Message announcing a case that has just been reported, with the open link bound to
     * {@code %open%} so a detective can claim it from the line that tells them about it.
     */
    public @Nullable Component getInvestigationReportedNotification(
            @NotNull Map<String, String> placeholders,
            @Nullable String linkMiniMessage) {
        return parseOrNull(MiniMessageUtil.composeTemplate(investigationReportedMiniMessage, Map.of(
                "%open%", linkMiniMessage == null ? "" : linkMiniMessage)), placeholders);
    }

    /**
     * Message for a detective whose current step changed.
     *
     * @param placeholders placeholder map to resolve
     * @return the resolved message, or {@code null} if this notification is disabled
     */
    public @Nullable Component getStepChangedNotification(
            @NotNull Map<String, String> placeholders,
            @Nullable String linkMiniMessage) {
        // The link goes in as a template rather than as a finished component, so its own markup -
        // the click included - is parsed as part of the line. Both sides are config, which is what
        // makes composing them sound. The reference inside it is then handled like any other
        // template's, by parseOrNull.
        return parseOrNull(MiniMessageUtil.composeTemplate(stepChangedMiniMessage, Map.of(
                "%open%", linkMiniMessage == null ? "" : linkMiniMessage)), placeholders);
    }

    /**
     * Message for a detective who has finished every step.
     *
     * @param placeholders placeholder map to resolve
     * @return the resolved message, or {@code null} if this notification is disabled
     */
    public @Nullable Component getAllStepsCompleteNotification(@NotNull Map<String, String> placeholders) {
        return parseOrNull(allStepsCompleteMiniMessage, placeholders);
    }

    /**
     * The configured label for the case link, unparsed, or {@code null} when the operator wants no
     * link. The click behaviour is attached by the caller, which is the only place that knows
     * which case the message is about.
     */
    public @Nullable String getOpenCaseLinkMiniMessage() {
        return openCaseLinkMiniMessage == null || openCaseLinkMiniMessage.isBlank()
                ? null
                : openCaseLinkMiniMessage;
    }

    /**
     * Whether this step's line carries the case link.
     * <p>
     * Listed in the file rather than decided here, so which steps get a link is something an
     * operator can read off the config instead of inferring from behaviour.
     *
     * @param stepKey the step's stable key, or null when there is no step
     */
    public boolean linksToCaseOn(@Nullable String stepKey) {
        return stepKey != null && openCaseLinkSteps.contains(stepKey);
    }

    /**
     * The sound that accompanies a step change - what actually makes a detective look up at the
     * action bar, since the message alone scrolls past.
     *
     * @return the configured sound key, or {@code null} when no sound is set
     */
    public @Nullable String getStepChangedSound() {
        return stepChangedSound == null || stepChangedSound.isBlank() ? null : stepChangedSound;
    }

    public float getStepChangedSoundVolume() {
        return stepChangedSoundVolume > 0.0d ? (float) stepChangedSoundVolume : 1.0f;
    }

    public float getStepChangedSoundPitch() {
        return stepChangedSoundPitch > 0.0d ? (float) stepChangedSoundPitch : 1.0f;
    }

    /**
     * Message for a detective dropped from an investigation due to inactivity.
     *
     * @param placeholders placeholder map to resolve
     * @return the resolved message, or {@code null} if this notification is disabled
     */
    public @Nullable Component getInactivityUnassignedNotification(@NotNull Map<String, String> placeholders) {
        return parseOrNull(inactivityUnassignedMiniMessage, placeholders);
    }

    /**
     * Message for a detective whose investigation went cold.
     *
     * @param placeholders placeholder map to resolve
     * @return the resolved message, or {@code null} if this notification is disabled
     */
    public @Nullable Component getInvestigationColdNotification(@NotNull Map<String, String> placeholders) {
        return parseOrNull(investigationColdMiniMessage, placeholders);
    }

    /**
     * Broadcast for online detectives when an investigation returns to the emergency queue.
     *
     * @param placeholders placeholder map to resolve
     * @return the resolved message, or {@code null} if this notification is disabled
     */
    public @Nullable Component getInvestigationAvailableNotification(@NotNull Map<String, String> placeholders) {
        return parseOrNull(investigationAvailableMiniMessage, placeholders);
    }

    /**
     * Message for a player assigned to an investigation by an admin.
     *
     * @param placeholders placeholder map to resolve
     * @return the resolved message, or {@code null} if this notification is disabled
     */
    public @Nullable Component getAdminAssignedNotification(@NotNull Map<String, String> placeholders) {
        return parseOrNull(adminAssignedMiniMessage, placeholders);
    }

    /**
     * Message for a player removed from an investigation by an admin.
     *
     * @param placeholders placeholder map to resolve
     * @return the resolved message, or {@code null} if this notification is disabled
     */
    public @Nullable Component getAdminUnassignedNotification(@NotNull Map<String, String> placeholders) {
        return parseOrNull(adminUnassignedMiniMessage, placeholders);
    }

    /**
     * Message for a detective whose progress unlocked one or more investigation sections.
     *
     * @param placeholders placeholder map to resolve
     * @return the resolved message, or {@code null} if this notification is disabled
     */
    public @Nullable Component getSectionUnlockedNotification(@NotNull Map<String, String> placeholders) {
        return parseOrNull(sectionUnlockedMiniMessage, placeholders);
    }

    /**
     * Message for a detective who just earned investigation progress.
     *
     * @param placeholders the resolved placeholders for this notification
     * @return the parsed component, or null when the template is blank (disabled)
     */
    public @Nullable Component getProgressAwardedNotification(@NotNull Map<String, String> placeholders) {
        return parseOrNull(progressAwardedMiniMessage, placeholders);
    }

    /**
     * Resolves a template, treating blank or missing (null) templates as "disabled" rather than as
     * an error — the generated config leaves absent YAML keys {@code null}, which here becomes the
     * off switch for the individual notification.
     */
    private static @Nullable Component parseOrNull(@Nullable String miniMessage, @NotNull Map<String, String> placeholders) {
        if (miniMessage == null || miniMessage.isBlank()) {
            return null;
        }
        return MiniMessageUtil.parseOrPlain(
                NotificationTemplates.withCaseReference(miniMessage, placeholders), placeholders);
    }

}
