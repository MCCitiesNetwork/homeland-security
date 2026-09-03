package net.democracycraft.homelandSecurity.internal.data.config.notification;

import net.democracycraft.democracyLib.api.config.ConfigValue;
import net.democracycraft.democracyLib.api.config.Configurable;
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
@Configurable(name = "GeneratedDetectiveNotificationConfig")
public class DetectiveNotificationConfig {

    @ConfigValue(fieldName = "inactivity-unassigned-minimessage", comment = "Sent to a detective dropped from an investigation for inactivity. Placeholders: %investigation_...% and %reason%. Leave empty to disable.")
    private final String inactivityUnassignedMiniMessage;

    @ConfigValue(fieldName = "investigation-cold-minimessage", comment = "Sent to each detective of a SEARCHED investigation that goes cold. Placeholders: %investigation_...% and %reason%. Leave empty to disable.")
    private final String investigationColdMiniMessage;

    @ConfigValue(fieldName = "investigation-available-minimessage", comment = "Broadcast to all online detectives when a dropped investigation returns to the emergency queue. Placeholders: %investigation_...%. Leave empty to disable.")
    private final String investigationAvailableMiniMessage;

    @ConfigValue(fieldName = "investigation-reported-minimessage", comment = "Broadcast to all online detectives when a crime is reported and a case opens for the first time. Placeholders: %investigation_...% and %open% (the clickable link configured at the bottom of this file). Distinct from investigation-available, which is a case somebody else gave up on. Leave empty to disable.")
    private final String investigationReportedMiniMessage;

    @ConfigValue(fieldName = "admin-assigned-minimessage", comment = "Sent to a player assigned to an investigation by an admin command. Placeholders: %investigation_...%. Leave empty to disable.")
    private final String adminAssignedMiniMessage;

    @ConfigValue(fieldName = "admin-unassigned-minimessage", comment = "Sent to a player removed from an investigation by an admin command. Placeholders: %investigation_...%. Leave empty to disable.")
    private final String adminUnassignedMiniMessage;

    @ConfigValue(fieldName = "section-unlocked-minimessage", comment = "Sent once to a detective when an award unlocks new investigation sections. Placeholders: %investigation_...%, %sections% (the unlocked sections by name, comma separated), %section_count% and %progress%. Off by default: a section opening is not something a detective acts on - the case screen shows what is readable and the locked buttons say what is not - so announcing it only crowded the step line, which is the one that tells them what to do next. If you turn it back on, write the wording to read for one section and for three, because a single analysis routinely opens several at once.")
    private final String sectionUnlockedMiniMessage;

    @ConfigValue(fieldName = "step-changed-minimessage", comment = "Sent to a detective when the step they are on changes, which is also when the action bar starts saying something new. Placeholders: %investigation_...%, %step% (the new step's name), %previous_step% and %open% (the clickable link configured at the bottom of this file). Just the step and the way to it: step names are imperative and some carry their own punctuation, so reading one into a sentence only ever worked for the steps that happen to be noun phrases. Leave empty to disable.")
    private final String stepChangedMiniMessage;

    @ConfigValue(fieldName = "step-changed-sound", comment = "Sound played with the step-changed message, e.g. minecraft:block.note_block.pling. This is what makes a detective look up at the action bar. Leave empty to play no sound.")
    private final String stepChangedSound;

    @ConfigValue(fieldName = "step-changed-sound-volume", comment = "Volume of the step-changed sound. A value of 0 or less falls back to 1.0.")
    private final double stepChangedSoundVolume;

    @ConfigValue(fieldName = "step-changed-sound-pitch", comment = "Pitch of the step-changed sound. A value of 0 or less falls back to 1.0.")
    private final double stepChangedSoundPitch;

    @ConfigValue(fieldName = "all-steps-complete-minimessage", comment = "Sent to a detective when every step is done. Placeholders: %investigation_...%. There is no %open% here - the link is only bound for the step-changed message. Leave empty to disable.")
    private final String allStepsCompleteMiniMessage;

    @ConfigValue(fieldName = "open-case-link-minimessage", comment = "Substituted for %open% in the step-changed message, for the steps listed below. Plain MiniMessage, so the click is yours to write - change the command, the label, add a hover, or drop the click entirely. %investigation_id% here is the case the message is about, and works inside the click argument. Leave empty for no link, in which case %open% renders as nothing.")
    private final String openCaseLinkMiniMessage;

    @ConfigValue(fieldName = "open-case-link-steps", comment = "Step keys whose message carries that link, e.g. solve-case. Most steps are worked out in the world - you walk to the scene, you brush it - and a link to a menu there is one more thing to dismiss. Solving is the step you finish from the screen the link opens, so it is the one that gets it. Leave empty to put a link on no step at all.")
    private final List<String> openCaseLinkSteps;

    @ConfigValue(fieldName = "progress-awarded-minimessage", comment = "Sent to a detective every time they earn investigation progress. Placeholders: %investigation_...%, %amount% (points earned), %total% (their progress after it) and %reason% (Brushed a clue, Analyzed evidence, Visited the crime scene, Progress adjusted). Off by default: award-all-clues-brushed is divided by clue count, so brushing a scene fired this once per clue, and the action bar already shows the current step and the clue count as it climbs. The step-changed line is what announces that something actually moved. Set a template here to turn the per-award narration back on.")
    private final String progressAwardedMiniMessage;

    public DetectiveNotificationConfig(
            @Nullable String inactivityUnassignedMiniMessage,
            @Nullable String investigationColdMiniMessage,
            @Nullable String investigationAvailableMiniMessage,
            @Nullable String investigationReportedMiniMessage,
            @Nullable String adminAssignedMiniMessage,
            @Nullable String adminUnassignedMiniMessage,
            @Nullable String sectionUnlockedMiniMessage,
            @Nullable String stepChangedMiniMessage,
            @Nullable String stepChangedSound,
            double stepChangedSoundVolume,
            double stepChangedSoundPitch,
            @Nullable String allStepsCompleteMiniMessage,
            @Nullable String openCaseLinkMiniMessage,
            @Nullable List<String> openCaseLinkSteps,
            @Nullable String progressAwardedMiniMessage
    ) {
        this.inactivityUnassignedMiniMessage = inactivityUnassignedMiniMessage;
        this.investigationColdMiniMessage = investigationColdMiniMessage;
        this.investigationAvailableMiniMessage = investigationAvailableMiniMessage;
        this.investigationReportedMiniMessage = investigationReportedMiniMessage;
        this.adminAssignedMiniMessage = adminAssignedMiniMessage;
        this.adminUnassignedMiniMessage = adminUnassignedMiniMessage;
        this.sectionUnlockedMiniMessage = sectionUnlockedMiniMessage;
        this.stepChangedMiniMessage = stepChangedMiniMessage;
        this.stepChangedSound = stepChangedSound;
        this.stepChangedSoundVolume = stepChangedSoundVolume;
        this.stepChangedSoundPitch = stepChangedSoundPitch;
        this.allStepsCompleteMiniMessage = allStepsCompleteMiniMessage;
        this.openCaseLinkMiniMessage = openCaseLinkMiniMessage;
        this.openCaseLinkSteps = openCaseLinkSteps == null ? List.of() : List.copyOf(openCaseLinkSteps);
        this.progressAwardedMiniMessage = progressAwardedMiniMessage;
    }

    public DetectiveNotificationConfig(@NotNull GeneratedDetectiveNotificationConfig generated) {
        this(
                generated.getInactivityUnassignedMiniMessage(),
                generated.getInvestigationColdMiniMessage(),
                generated.getInvestigationAvailableMiniMessage(),
                generated.getInvestigationReportedMiniMessage(),
                generated.getAdminAssignedMiniMessage(),
                generated.getAdminUnassignedMiniMessage(),
                generated.getSectionUnlockedMiniMessage(),
                generated.getStepChangedMiniMessage(),
                generated.getStepChangedSound(),
                generated.getStepChangedSoundVolume(),
                generated.getStepChangedSoundPitch(),
                generated.getAllStepsCompleteMiniMessage(),
                generated.getOpenCaseLinkMiniMessage(),
                generated.getOpenCaseLinkSteps(),
                generated.getProgressAwardedMiniMessage()
        );
    }

    /**
     * Message for a detective whose current step changed.
     *
     * @param placeholders placeholder map to resolve
     * @return the resolved message, or {@code null} if this notification is disabled
     */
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