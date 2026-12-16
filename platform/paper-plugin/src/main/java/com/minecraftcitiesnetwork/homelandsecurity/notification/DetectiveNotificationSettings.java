package com.minecraftcitiesnetwork.homelandsecurity.notification;

import com.minecraftcitiesnetwork.homelandsecurity.config.SoundKeys;
import com.minecraftcitiesnetwork.homelandsecurity.config.SoundSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;
import com.minecraftcitiesnetwork.homelandsecurity.text.MiniMessageUtil;
import com.minecraftcitiesnetwork.homelandsecurity.util.DurationUtil;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Message templates for detective notifications.
 * <p>
 * Every template is a MiniMessage string resolved with the investigation's placeholder map
 * ({@code %investigation_title%}, {@code %investigation_id%}, {@code %investigation_status%},
 * {@code %clue_count%}, {@code %crime_world%}, {@code %crime_x/y/z%}, …) plus {@code %reason%}
 * where noted. A blank or missing template disables that notification entirely: the getters
 * are empty and the notification service skips delivery. The sound and the open-case
 * link are switched off by a blank the same way, and read as the empty string; ask
 * {@link #playsStepChangedSound()} and {@link #hasOpenCaseLink()} before reading them.
 */
@ConfigSerializable
public record DetectiveNotificationSettings(
        @Setting("inactivity-unassigned-minimessage") @Required @NotNull String inactivityUnassignedMiniMessage,
        @Setting("investigation-cold-minimessage") @Required @NotNull String investigationColdMiniMessage,
        @Setting("investigation-available-minimessage") @Required @NotNull String investigationAvailableMiniMessage,
        @Setting("investigation-reported-minimessage") @Required @NotNull String investigationReportedMiniMessage,
        @Setting("admin-assigned-minimessage") @Required @NotNull String adminAssignedMiniMessage,
        @Setting("admin-unassigned-minimessage") @Required @NotNull String adminUnassignedMiniMessage,
        @Setting("section-unlocked-minimessage") @Required @NotNull String sectionUnlockedMiniMessage,
        @Setting("step-changed-minimessage") @Required @NotNull String stepChangedMiniMessage,
        @Setting("step-changed-sound") @Required @NotNull String stepChangedSound,
        @Setting("step-changed-sound-volume") float stepChangedSoundVolume,
        @Setting("step-changed-sound-pitch") float stepChangedSoundPitch,
        @Setting("all-steps-complete-minimessage") @Required @NotNull String allStepsCompleteMiniMessage,
        @Setting("open-case-link-minimessage") @Required @NotNull String openCaseLinkMiniMessage,
        @Setting("open-case-link-steps") @Required @NotNull List<String> openCaseLinkSteps,
        @Setting("progress-awarded-minimessage") @Required @NotNull String progressAwardedMiniMessage,
        @Setting("dropped-reason") @Required @NotNull String droppedReason,
        @Setting("last-detective-removed-reason") @Required @NotNull String lastDetectiveRemovedReason,
        @Setting("inactivity-reason") @Required @NotNull String inactivityReason
) implements SoundSettings {

    public DetectiveNotificationSettings {
        openCaseLinkSteps = List.copyOf(openCaseLinkSteps);
        openCaseLinkMiniMessage = openCaseLinkMiniMessage.isBlank() ? "" : openCaseLinkMiniMessage;
        stepChangedSound = stepChangedSound.isBlank() ? "" : stepChangedSound;
        stepChangedSoundVolume = stepChangedSoundVolume > 0.0F ? stepChangedSoundVolume : 1.0F;
        stepChangedSoundPitch = stepChangedSoundPitch > 0.0F ? stepChangedSoundPitch : 1.0F;
    }

    /** Whether a sound plays when a detective's step changes; blank in the file switches it off. */
    public boolean playsStepChangedSound() {
        return SoundKeys.of(stepChangedSound).isPresent();
    }

    @Override
    public @NotNull Map<String, String> soundKeys() {
        return SoundSettings.ordered("step-changed-sound", stepChangedSound);
    }

    /**
     * The reason a detective is given when nobody worked the case for longer than the limit.
     *
     * @param thresholdMillis the limit the case went past
     */
    public @NotNull String inactivityReasonAfter(long thresholdMillis) {
        return inactivityReason.replace("%duration%", DurationUtil.format(thresholdMillis));
    }

    /** Whether the detective's line carries a link that opens the case; blank in the file switches it off. */
    public boolean hasOpenCaseLink() {
        return !openCaseLinkMiniMessage.isEmpty();
    }

    /**
     * Message announcing a case that has just been reported, with the open link bound to
     * {@code %open%} so a detective can claim it from the line that tells them about it.
     */
    public @NotNull Optional<Component> getInvestigationReportedNotification(
            @NotNull Map<String, String> placeholders,
            @NotNull String linkMiniMessage) {
        return parse(withLink(investigationReportedMiniMessage, linkMiniMessage), placeholders);
    }

    /**
     * Message for a detective whose current step changed.
     *
     * @param placeholders placeholder map to resolve
     * @return the resolved message, empty if this notification is disabled
     */
    public @NotNull Optional<Component> getStepChangedNotification(
            @NotNull Map<String, String> placeholders,
            @NotNull String linkMiniMessage) {
        // The link goes in as a template rather than as a finished component, so its own markup -
        // the click included - is parsed as part of the line. Both sides are config, which is what
        // makes composing them sound. The reference inside it is then handled like any other
        // template's, by parse.
        return parse(withLink(stepChangedMiniMessage, linkMiniMessage), placeholders);
    }

    /**
     * A line with its link in place of {@code %open%}. With no link, the space the line leaves
     * before it goes too: "Search for Clues " used to end in one. Only a space at the end goes, which
     * is where the shipped lines have {@code %open%}; one an operator puts mid-line leaves two spaces.
     */
    private static @NotNull String withLink(@NotNull String template, @NotNull String linkMiniMessage) {
        String composed = MiniMessageUtil.composeTemplate(template, Map.of("%open%", linkMiniMessage));
        return linkMiniMessage.isBlank() ? composed.stripTrailing() : composed;
    }

    /**
     * Message for a detective who has finished every step.
     *
     * @param placeholders placeholder map to resolve
     * @return the resolved message, empty if this notification is disabled
     */
    public @NotNull Optional<Component> getAllStepsCompleteNotification(@NotNull Map<String, String> placeholders) {
        return parse(allStepsCompleteMiniMessage, placeholders);
    }

    /**
     * Whether this step's line carries the case link.
     * <p>
     * Listed in the file rather than decided here, so which steps get a link is something an
     * operator can read off the config instead of inferring from behaviour.
     *
     * @param stepKey the step's stable key
     */
    public boolean linksToCaseOn(@NotNull String stepKey) {
        return openCaseLinkSteps.contains(stepKey);
    }

    /**
     * Message for a detective dropped from an investigation due to inactivity.
     *
     * @param placeholders placeholder map to resolve
     * @return the resolved message, empty if this notification is disabled
     */
    public @NotNull Optional<Component> getInactivityUnassignedNotification(@NotNull Map<String, String> placeholders) {
        return parse(inactivityUnassignedMiniMessage, placeholders);
    }

    /**
     * Message for a detective whose investigation went cold.
     *
     * @param placeholders placeholder map to resolve
     * @return the resolved message, empty if this notification is disabled
     */
    public @NotNull Optional<Component> getInvestigationColdNotification(@NotNull Map<String, String> placeholders) {
        return parse(investigationColdMiniMessage, placeholders);
    }

    /**
     * Broadcast for online detectives when an investigation returns to the emergency queue.
     *
     * @param placeholders placeholder map to resolve
     * @return the resolved message, empty if this notification is disabled
     */
    public @NotNull Optional<Component> getInvestigationAvailableNotification(@NotNull Map<String, String> placeholders) {
        return parse(investigationAvailableMiniMessage, placeholders);
    }

    /**
     * Message for a player assigned to an investigation by an admin.
     *
     * @param placeholders placeholder map to resolve
     * @return the resolved message, empty if this notification is disabled
     */
    public @NotNull Optional<Component> getAdminAssignedNotification(@NotNull Map<String, String> placeholders) {
        return parse(adminAssignedMiniMessage, placeholders);
    }

    /**
     * Message for a player removed from an investigation by an admin.
     *
     * @param placeholders placeholder map to resolve
     * @return the resolved message, empty if this notification is disabled
     */
    public @NotNull Optional<Component> getAdminUnassignedNotification(@NotNull Map<String, String> placeholders) {
        return parse(adminUnassignedMiniMessage, placeholders);
    }

    /**
     * Message for a detective whose progress unlocked one or more investigation sections.
     *
     * @param placeholders placeholder map to resolve
     * @return the resolved message, empty if this notification is disabled
     */
    public @NotNull Optional<Component> getSectionUnlockedNotification(@NotNull Map<String, String> placeholders) {
        return parse(sectionUnlockedMiniMessage, placeholders);
    }

    /**
     * Message for a detective who just earned investigation progress.
     *
     * @param placeholders the resolved placeholders for this notification
     * @return the parsed component, empty when the template is blank (disabled)
     */
    public @NotNull Optional<Component> getProgressAwardedNotification(@NotNull Map<String, String> placeholders) {
        return parse(progressAwardedMiniMessage, placeholders);
    }

    /**
     * Resolves a template, treating a blank template as "disabled" rather than as an error.
     */
    private static @NotNull Optional<Component> parse(@NotNull String miniMessage, @NotNull Map<String, String> placeholders) {
        if (miniMessage.isBlank()) {
            return Optional.empty();
        }
        return Optional.of(MiniMessageUtil.parseOrPlain(
                NotificationTemplates.withCaseReference(miniMessage, placeholders), placeholders));
    }

}
