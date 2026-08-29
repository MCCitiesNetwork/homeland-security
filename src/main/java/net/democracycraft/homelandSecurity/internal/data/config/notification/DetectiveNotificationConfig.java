package net.democracycraft.homelandSecurity.internal.data.config.notification;

import net.democracycraft.democracyLib.api.config.ConfigValue;
import net.democracycraft.democracyLib.api.config.Configurable;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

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

    @ConfigValue(fieldName = "admin-assigned-minimessage", comment = "Sent to a player assigned to an investigation by an admin command. Placeholders: %investigation_...%. Leave empty to disable.")
    private final String adminAssignedMiniMessage;

    @ConfigValue(fieldName = "admin-unassigned-minimessage", comment = "Sent to a player removed from an investigation by an admin command. Placeholders: %investigation_...%. Leave empty to disable.")
    private final String adminUnassignedMiniMessage;

    @ConfigValue(fieldName = "section-unlocked-minimessage", comment = "Sent to a detective whose progress unlocks a new investigation section. Placeholders: %investigation_...%, %section% (BASIC_INFO, CLUES, SUSPECTS, VICTIM_DETAILS, CRIME_SCENE, FIGHT_DETAILS, SOLVE_CASE) and %progress%. Leave empty to disable.")
    private final String sectionUnlockedMiniMessage;

    @ConfigValue(fieldName = "progress-awarded-minimessage", comment = "Sent to a detective every time they earn investigation progress. Placeholders: %investigation_...%, %amount% (points earned), %total% (their progress after it) and %reason% (Brushed a clue, Analyzed evidence, Visited the crime scene, Progress adjusted). Leave empty to disable.")
    private final String progressAwardedMiniMessage;

    public DetectiveNotificationConfig(
            @Nullable String inactivityUnassignedMiniMessage,
            @Nullable String investigationColdMiniMessage,
            @Nullable String investigationAvailableMiniMessage,
            @Nullable String adminAssignedMiniMessage,
            @Nullable String adminUnassignedMiniMessage,
            @Nullable String sectionUnlockedMiniMessage,
            @Nullable String progressAwardedMiniMessage
    ) {
        this.inactivityUnassignedMiniMessage = inactivityUnassignedMiniMessage;
        this.investigationColdMiniMessage = investigationColdMiniMessage;
        this.investigationAvailableMiniMessage = investigationAvailableMiniMessage;
        this.adminAssignedMiniMessage = adminAssignedMiniMessage;
        this.adminUnassignedMiniMessage = adminUnassignedMiniMessage;
        this.sectionUnlockedMiniMessage = sectionUnlockedMiniMessage;
        this.progressAwardedMiniMessage = progressAwardedMiniMessage;
    }

    public DetectiveNotificationConfig(@NotNull GeneratedDetectiveNotificationConfig generated) {
        this(
                generated.getInactivityUnassignedMiniMessage(),
                generated.getInvestigationColdMiniMessage(),
                generated.getInvestigationAvailableMiniMessage(),
                generated.getAdminAssignedMiniMessage(),
                generated.getAdminUnassignedMiniMessage(),
                generated.getSectionUnlockedMiniMessage(),
                generated.getProgressAwardedMiniMessage()
        );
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
     * Message for a detective whose progress unlocked a new investigation section.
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
        return MiniMessageUtil.parseOrPlain(miniMessage, placeholders);
    }
}