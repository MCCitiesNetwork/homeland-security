package net.democracycraft.homelandSecurity.internal.service;

import net.democracycraft.homelandSecurity.internal.util.StyledLog;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.progress.InvestigationSection;
import net.democracycraft.homelandSecurity.api.service.DetectiveNotificationService;
import net.democracycraft.homelandSecurity.api.util.CaseReference;
import net.democracycraft.homelandSecurity.api.util.DisplayValues;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.democracycraft.homelandSecurity.internal.data.config.notification.DetectiveNotificationConfig;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.key.InvalidKeyException;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Config-driven implementation of {@link DetectiveNotificationService}.
 * <p>
 * This layer only resolves templates from {@link DetectiveNotificationConfig} — delivery, including
 * the offline fallback, is inherited from {@link AbstractNotificationService}. A blank template
 * resolves to {@code null}, which the delivery layer drops, disabling that notification.
 * <p>
 * Safe to construct before configs are loaded: the config is fetched lazily at send time and
 * delivery is quietly skipped while it is unavailable.
 */
public class DetectiveNotificationServiceImp extends AbstractNotificationService implements DetectiveNotificationService {

    public DetectiveNotificationServiceImp(@NotNull HomelandSecurity plugin) {
        super(plugin);
    }

    @Override
    public void notifyDroppedForInactivity(@NotNull UUID detectiveId, @NotNull Investigation<?, ?> investigation, @NotNull String reason) {
        DetectiveNotificationConfig config = config();
        if (config == null) {
            return;
        }
        notify(detectiveId, config.getInactivityUnassignedNotification(placeholders(investigation, reason)));
    }

    @Override
    public void notifyInvestigationWentCold(@NotNull UUID detectiveId, @NotNull Investigation<?, ?> investigation, @NotNull String reason) {
        DetectiveNotificationConfig config = config();
        if (config == null) {
            return;
        }
        notify(detectiveId, config.getInvestigationColdNotification(placeholders(investigation, reason)));
    }

    @Override
    public void notifyAssignedByAdmin(@NotNull UUID detectiveId, @NotNull Investigation<?, ?> investigation) {
        DetectiveNotificationConfig config = config();
        if (config == null) {
            return;
        }
        notify(detectiveId, config.getAdminAssignedNotification(investigation.getPlaceholders()));
    }

    @Override
    public void notifyUnassignedByAdmin(@NotNull UUID detectiveId, @NotNull Investigation<?, ?> investigation) {
        DetectiveNotificationConfig config = config();
        if (config == null) {
            return;
        }
        notify(detectiveId, config.getAdminUnassignedNotification(investigation.getPlaceholders()));
    }

    @Override
    public void broadcastInvestigationAvailable(@NotNull Investigation<?, ?> investigation) {
        DetectiveNotificationConfig config = config();
        if (config == null) {
            return;
        }
        broadcast(
                HomelandSecurityPermission.DETECTIVE,
                config.getInvestigationAvailableNotification(investigation.getPlaceholders())
        );
    }

    @Override
    public void notifySectionsUnlocked(
            @NotNull UUID detectiveId,
            @NotNull Investigation<?, ?> investigation,
            @NotNull List<InvestigationSection> sections,
            int progress) {
        DetectiveNotificationConfig config = config();
        if (config == null || sections.isEmpty()) {
            return;
        }

        Map<String, String> placeholders = investigation.getPlaceholders();
        // Names as a detective would say them. The enum spells them BASIC_INFO and VICTIM_DETAILS,
        // which reads as a debug dump rather than as something that happened in the case.
        placeholders.put("%sections%", sections.stream()
                .map(DisplayValues::section)
                .collect(Collectors.joining(", ")));
        placeholders.put("%section_count%", String.valueOf(sections.size()));
        placeholders.put("%progress%", String.valueOf(progress));

        notify(detectiveId, config.getSectionUnlockedNotification(placeholders));
    }

    @Override
    public void notifyStepChanged(
            @NotNull UUID detectiveId,
            @NotNull Investigation<?, ?> investigation,
            @Nullable String stepKey,
            @Nullable Component stepName,
            @Nullable Component previousName) {
        DetectiveNotificationConfig config = config();
        if (config == null) {
            return;
        }

        PlainTextComponentSerializer plainText = PlainTextComponentSerializer.plainText();
        Map<String, String> placeholders = investigation.getPlaceholders();
        placeholders.put("%step%", stepName == null ? "" : plainText.serialize(stepName));
        placeholders.put("%previous_step%", previousName == null ? "" : plainText.serialize(previousName));

        // No step left means the case is worked through, which reads differently from moving on.
        Component message = stepName == null
                ? config.getAllStepsCompleteNotification(placeholders)
                : config.getStepChangedNotification(placeholders, openCaseLink(config, stepKey));

        notify(detectiveId, message);

        if (message != null) {
            playStepChangedSound(detectiveId, config);
        }
    }

    /**
     * The link template for this step, or null when this step does not carry one.
     * <p>
     * Only the steps the config names, because most steps are not finished on the case screen -
     * visiting the scene and brushing it are done out in the world, where a link to a menu is one
     * more thing to dismiss. Solving is the step you complete from the screen the link opens.
     * <p>
     * The template itself is left alone: what the link says and what clicking it runs are written
     * in MiniMessage in the config, not assembled here.
     */
    private @Nullable String openCaseLink(
            @NotNull DetectiveNotificationConfig config,
            @Nullable String stepKey) {
        return config.linksToCaseOn(stepKey) ? config.getOpenCaseLinkMiniMessage() : null;
    }

    /**
     * The sound is the point: a line in chat scrolls, but a note makes a detective look up at the
     * bar that just changed.
     */
    private void playStepChangedSound(@NotNull UUID detectiveId, @NotNull DetectiveNotificationConfig config) {
        String soundKey = config.getStepChangedSound();
        if (soundKey == null) {
            return;
        }

        Player detective = plugin.getServer().getPlayer(detectiveId);
        if (detective == null) {
            return;
        }

        Key key;
        try {
            key = Key.key(soundKey);
        } catch (InvalidKeyException malformed) {
            // Matches how the celebration config treats a bad key: warn once, carry on silently.
            StyledLog.warn(plugin.getComponentLogger(), Component.text(
                    "step-changed-sound is not a valid sound key, so no sound plays: " + soundKey));
            return;
        }

        detective.playSound(Sound.sound(
                key,
                Sound.Source.PLAYER,
                config.getStepChangedSoundVolume(),
                config.getStepChangedSoundPitch()));
    }

    @Override
    public void notifyProgressAwarded(@NotNull UUID detectiveId, @NotNull Investigation<?, ?> investigation, int amount, int totalProgress, @NotNull String reason) {
        DetectiveNotificationConfig config = config();
        if (config == null) {
            return;
        }

        Map<String, String> placeholders = placeholders(investigation, reason);
        placeholders.put("%amount%", String.valueOf(amount));
        placeholders.put("%total%", String.valueOf(totalProgress));

        notify(detectiveId, config.getProgressAwardedNotification(placeholders));
    }

    private @NotNull Map<String, String> placeholders(@NotNull Investigation<?, ?> investigation, @NotNull String reason) {
        Map<String, String> placeholders = investigation.getPlaceholders();
        placeholders.put("%reason%", reason);
        return placeholders;
    }

    private @Nullable DetectiveNotificationConfig config() {
        try {
            return plugin.getDetectiveNotificationConfig();
        } catch (IllegalStateException notLoaded) {
            return null;
        }
    }
}