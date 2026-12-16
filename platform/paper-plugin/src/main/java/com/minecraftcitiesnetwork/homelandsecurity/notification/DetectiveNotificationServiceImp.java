package com.minecraftcitiesnetwork.homelandsecurity.notification;

import com.minecraftcitiesnetwork.homelandsecurity.config.SoundKeys;
import org.bukkit.plugin.Plugin;
import java.util.function.Supplier;
import com.minecraftcitiesnetwork.homelandsecurity.api.notification.OfflineMessageService;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.Investigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.progress.InvestigationSection;
import com.minecraftcitiesnetwork.homelandsecurity.api.notification.DetectiveNotificationService;
import com.minecraftcitiesnetwork.homelandsecurity.api.util.DisplayValues;
import com.minecraftcitiesnetwork.homelandsecurity.api.permission.HomelandSecurityPermission;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Config-driven implementation of {@link DetectiveNotificationService}.
 * <p>
 * This layer only resolves templates from {@link DetectiveNotificationSettings} — delivery, including
 * the offline fallback, is inherited from {@link AbstractNotificationService}. A blank template
 * resolves to nothing, and nothing is sent, disabling that notification.
 * <p>
 * Safe to construct before configs are loaded: the config is fetched lazily at send time and
 * delivery is quietly skipped while it is unavailable.
 */
public class DetectiveNotificationServiceImp extends AbstractNotificationService implements DetectiveNotificationService {

    private final @NotNull Supplier<DetectiveNotificationSettings> detectiveNotificationConfig;

    public DetectiveNotificationServiceImp(@NotNull Plugin plugin, @NotNull Supplier<OfflineMessageService> offlineMessageService,
            @NotNull Supplier<DetectiveNotificationSettings> detectiveNotificationConfig) {
        super(plugin, offlineMessageService);
        this.detectiveNotificationConfig = detectiveNotificationConfig;
    }

    @Override
    public void notifyDroppedForInactivity(@NotNull UUID detectiveId, @NotNull Investigation<?, ?> investigation, @NotNull String reason) {
        Optional<DetectiveNotificationSettings> loaded = config();
        if (loaded.isEmpty()) {
            return;
        }
        DetectiveNotificationSettings config = loaded.orElseThrow();
        config.getInactivityUnassignedNotification(placeholders(investigation, reason))
                .ifPresent(message -> notify(detectiveId, message));
    }

    @Override
    public void notifyInvestigationWentCold(@NotNull UUID detectiveId, @NotNull Investigation<?, ?> investigation, @NotNull String reason) {
        Optional<DetectiveNotificationSettings> loaded = config();
        if (loaded.isEmpty()) {
            return;
        }
        DetectiveNotificationSettings config = loaded.orElseThrow();
        config.getInvestigationColdNotification(placeholders(investigation, reason))
                .ifPresent(message -> notify(detectiveId, message));
    }

    @Override
    public void notifyAssignedByAdmin(@NotNull UUID detectiveId, @NotNull Investigation<?, ?> investigation) {
        Optional<DetectiveNotificationSettings> loaded = config();
        if (loaded.isEmpty()) {
            return;
        }
        DetectiveNotificationSettings config = loaded.orElseThrow();
        config.getAdminAssignedNotification(investigation.placeholders())
                .ifPresent(message -> notify(detectiveId, message));
    }

    @Override
    public void notifyUnassignedByAdmin(@NotNull UUID detectiveId, @NotNull Investigation<?, ?> investigation) {
        Optional<DetectiveNotificationSettings> loaded = config();
        if (loaded.isEmpty()) {
            return;
        }
        DetectiveNotificationSettings config = loaded.orElseThrow();
        config.getAdminUnassignedNotification(investigation.placeholders())
                .ifPresent(message -> notify(detectiveId, message));
    }

    @Override
    public void broadcastInvestigationAvailable(@NotNull Investigation<?, ?> investigation) {
        Optional<DetectiveNotificationSettings> loaded = config();
        if (loaded.isEmpty()) {
            return;
        }
        DetectiveNotificationSettings config = loaded.orElseThrow();
        config.getInvestigationAvailableNotification(investigation.placeholders())
                .ifPresent(message -> broadcast(HomelandSecurityPermission.DETECTIVE, message));
    }

    @Override
    public void notifySectionsUnlocked(
            @NotNull UUID detectiveId,
            @NotNull Investigation<?, ?> investigation,
            @NotNull List<InvestigationSection> sections,
            int progress) {
        Optional<DetectiveNotificationSettings> loaded = config();
        if (loaded.isEmpty() || sections.isEmpty()) {
            return;
        }
        DetectiveNotificationSettings config = loaded.orElseThrow();

        Map<String, String> placeholders = investigation.placeholders();
        // Names as a detective would say them. The enum spells them BASIC_INFO and VICTIM_DETAILS,
        // which reads as a debug dump rather than as something that happened in the case.
        placeholders.put("%sections%", sections.stream()
                .map(DisplayValues::section)
                .collect(Collectors.joining(", ")));
        placeholders.put("%section_count%", String.valueOf(sections.size()));
        placeholders.put("%progress%", String.valueOf(progress));

        config.getSectionUnlockedNotification(placeholders)
                .ifPresent(message -> notify(detectiveId, message));
    }

    @Override
    public void notifyStepChanged(
            @NotNull UUID detectiveId,
            @NotNull Investigation<?, ?> investigation,
            @NotNull String stepKey,
            @NotNull Component stepName,
            @NotNull Component previousName) {
        Optional<DetectiveNotificationSettings> loaded = config();
        if (loaded.isEmpty()) {
            return;
        }
        DetectiveNotificationSettings config = loaded.orElseThrow();

        PlainTextComponentSerializer plainText = PlainTextComponentSerializer.plainText();
        Map<String, String> placeholders = investigation.placeholders();
        placeholders.put("%step%", plainText.serialize(stepName));
        placeholders.put("%previous_step%", plainText.serialize(previousName));

        config.getStepChangedNotification(placeholders, openCaseLink(config, stepKey).orElse(""))
                .ifPresent(message -> {
                    notify(detectiveId, message);
                    playStepChangedSound(detectiveId, config);
                });
    }

    @Override
    public void notifyAllStepsComplete(
            @NotNull UUID detectiveId,
            @NotNull Investigation<?, ?> investigation,
            @NotNull Component previousName) {
        Optional<DetectiveNotificationSettings> loaded = config();
        if (loaded.isEmpty()) {
            return;
        }
        DetectiveNotificationSettings config = loaded.orElseThrow();

        PlainTextComponentSerializer plainText = PlainTextComponentSerializer.plainText();
        Map<String, String> placeholders = investigation.placeholders();
        placeholders.put("%step%", "");
        placeholders.put("%previous_step%", plainText.serialize(previousName));

        // No step left means the case is worked through, which reads differently from moving on.
        config.getAllStepsCompleteNotification(placeholders)
                .ifPresent(message -> {
                    notify(detectiveId, message);
                    playStepChangedSound(detectiveId, config);
                });
    }

    /**
     * The link template for this step, or empty when this step does not carry one.
     * <p>
     * Only the steps the config names, because most steps are not finished on the case screen -
     * visiting the scene and brushing it are done out in the world, where a link to a menu is one
     * more thing to dismiss. Solving is the step you complete from the screen the link opens.
     * <p>
     * The template itself is left alone: what the link says and what clicking it runs are written
     * in MiniMessage in the config, not assembled here.
     */
    private @NotNull Optional<String> openCaseLink(
            @NotNull DetectiveNotificationSettings config,
            @NotNull String stepKey) {
        return config.linksToCaseOn(stepKey) && config.hasOpenCaseLink() ? Optional.of(config.openCaseLinkMiniMessage()) : Optional.empty();
    }

    /**
     * The sound is the point: a line in chat scrolls, but a note makes a detective look up at the
     * bar that just changed.
     */
    private void playStepChangedSound(@NotNull UUID detectiveId, @NotNull DetectiveNotificationSettings config) {
        if (!config.playsStepChangedSound()) {
            return;
        }
        String soundKey = config.stepChangedSound();

        Player detective = plugin.getServer().getPlayer(detectiveId);
        if (detective == null) {
            return;
        }

        // A key that is not a sound was refused when the file was loaded, and playsStepChangedSound said so.
        detective.playSound(Sound.sound(
                SoundKeys.of(soundKey).orElseThrow(),
                Sound.Source.PLAYER,
                config.stepChangedSoundVolume(),
                config.stepChangedSoundPitch()));
    }

    @Override
    public void notifyProgressAwarded(@NotNull UUID detectiveId, @NotNull Investigation<?, ?> investigation, int amount, int totalProgress,
            @NotNull String reason) {
        Optional<DetectiveNotificationSettings> loaded = config();
        if (loaded.isEmpty()) {
            return;
        }
        DetectiveNotificationSettings config = loaded.orElseThrow();

        Map<String, String> placeholders = placeholders(investigation, reason);
        placeholders.put("%amount%", String.valueOf(amount));
        placeholders.put("%total%", String.valueOf(totalProgress));

        config.getProgressAwardedNotification(placeholders)
                .ifPresent(message -> notify(detectiveId, message));
    }

    private @NotNull Map<String, String> placeholders(@NotNull Investigation<?, ?> investigation, @NotNull String reason) {
        Map<String, String> placeholders = investigation.placeholders();
        placeholders.put("%reason%", reason);
        return placeholders;
    }

    private @NotNull Optional<DetectiveNotificationSettings> config() {
        try {
            return Optional.of(detectiveNotificationConfig.get());
        } catch (IllegalStateException notLoaded) {
            return Optional.empty();
        }
    }
}