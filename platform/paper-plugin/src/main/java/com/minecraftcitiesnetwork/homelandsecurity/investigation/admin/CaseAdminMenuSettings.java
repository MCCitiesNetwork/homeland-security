package com.minecraftcitiesnetwork.homelandsecurity.investigation.admin;

import org.jetbrains.annotations.NotNull;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/investigation/case-admin-menu.yml}, as Configurate
 * reads them. {@link CaseAdminMenuConfig} is built from this and is what the plugin uses; what each
 * setting does is written above it in the file.
 */
@ConfigSerializable
public record CaseAdminMenuSettings(
        @Setting("title-area") @Required @NotNull String titleArea,
        @Setting("title-subject") @Required @NotNull String titleSubject,
        @Setting("status-minimessage") @Required @NotNull String statusMiniMessage,
        @Setting("detectives-minimessage") @Required @NotNull String detectivesMiniMessage,
        @Setting("detective-line-minimessage") @Required @NotNull String detectiveLineMiniMessage,
        @Setting("no-detectives-minimessage") @Required @NotNull String noDetectivesMiniMessage,
        @Setting("status-input-label") @Required @NotNull String statusInputLabel,
        @Setting("add-detective-input-label") @Required @NotNull String addDetectiveInputLabel,
        @Setting("add-detective-input-max-length") int addDetectiveInputMaxLength,
        @Setting("add-detective-label") @Required @NotNull String addDetectiveLabel,
        @Setting("save-status-label") @Required @NotNull String saveStatusLabel,
        @Setting("remove-detective-label") @Required @NotNull String removeDetectiveLabel,
        @Setting("clues-label") @Required @NotNull String cluesLabel,
        @Setting("set-progress-label") @Required @NotNull String setProgressLabel,
        @Setting("delete-label") @Required @NotNull String deleteLabel,
        @Setting("status-saved-minimessage") @Required @NotNull String statusSavedMiniMessage,
        @Setting("detective-added-minimessage") @Required @NotNull String detectiveAddedMiniMessage,
        @Setting("missing-name-minimessage") @Required @NotNull String missingNameMiniMessage,
        @Setting("player-not-found-minimessage") @Required @NotNull String playerNotFoundMiniMessage,
        @Setting("already-on-case-minimessage") @Required @NotNull String alreadyOnCaseMiniMessage,
        @Setting("case-gone-minimessage") @Required @NotNull String caseGoneMiniMessage,
        @Setting("preview-failed-minimessage") @Required @NotNull String previewFailedMiniMessage
) implements ScreenSettings {

    /** A box that takes no text cannot be typed in, so the add box takes at least one character. */
    public CaseAdminMenuSettings {
        addDetectiveInputMaxLength = Math.max(1, addDetectiveInputMaxLength);
    }
}
