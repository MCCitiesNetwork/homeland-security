package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation;

import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/investigation/case-admin-menu.yml}, as Configurate
 * reads them. {@link CaseAdminMenuConfig} is built from this and is what the plugin uses; what each
 * setting does is written above it in the file.
 */
@ConfigSerializable
public record CaseAdminMenuSettings(
        @Setting("title-area") String titleArea,
        @Setting("title-subject") String titleSubject,
        @Setting("status-minimessage") String statusMiniMessage,
        @Setting("detectives-minimessage") String detectivesMiniMessage,
        @Setting("detective-line-minimessage") String detectiveLineMiniMessage,
        @Setting("no-detectives-minimessage") String noDetectivesMiniMessage,
        @Setting("status-input-label") String statusInputLabel,
        @Setting("add-detective-input-label") String addDetectiveInputLabel,
        @Setting("add-detective-input-max-length") int addDetectiveInputMaxLength,
        @Setting("add-detective-label") String addDetectiveLabel,
        @Setting("save-status-label") String saveStatusLabel,
        @Setting("remove-detective-label") String removeDetectiveLabel,
        @Setting("clues-label") String cluesLabel,
        @Setting("set-progress-label") String setProgressLabel,
        @Setting("delete-label") String deleteLabel,
        @Setting("status-saved-minimessage") String statusSavedMiniMessage,
        @Setting("detective-added-minimessage") String detectiveAddedMiniMessage,
        @Setting("missing-name-minimessage") String missingNameMiniMessage,
        @Setting("player-not-found-minimessage") String playerNotFoundMiniMessage,
        @Setting("already-on-case-minimessage") String alreadyOnCaseMiniMessage,
        @Setting("case-gone-minimessage") String caseGoneMiniMessage,
        @Setting("preview-failed-minimessage") String previewFailedMiniMessage
) implements ScreenSettings {

    /** A box that takes no text cannot be typed in, so the add box takes at least one character. */
    public CaseAdminMenuSettings {
        addDetectiveInputMaxLength = Math.max(1, addDetectiveInputMaxLength);
    }
}
