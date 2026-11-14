package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/dialog-style.yml}, as Configurate reads them.
 * {@link DialogStyle} is built from this and is what the plugin uses; what each setting does is
 * written above it in the file.
 */
@ConfigSerializable
public record DialogStyleSettings(
        @Setting("button-width") int buttonWidth,
        @Setting("body-width") int bodyWidth,
        @Setting("list-page-size") int listPageSize,
        @Setting("close-label") String closeLabel,
        @Setting("cancel-label") String cancelLabel,
        @Setting("back-label-prefix") String backLabelPrefix,
        @Setting("previous-page-label") String previousPageLabel,
        @Setting("next-page-label") String nextPageLabel,
        @Setting("apply-label") String applyLabel,
        @Setting("page-info") String pageInfo,
        @Setting("page-input-label") String pageInputLabel,
        @Setting("bad-page-status") String badPageStatus,
        @Setting("loading-title") String loadingTitle,
        @Setting("loading-text") String loadingText,
        @Setting("load-failed-status") String loadFailedStatus,
        @Setting("action-failed-status") String actionFailedStatus,
        @Setting("not-ready-status") String notReadyStatus,
        @Setting("case-gone-status") String caseGoneStatus,
        @Setting("open-colour") String openColour,
        @Setting("screen-button-colour") String screenButtonColour,
        @Setting("action-button-colour") String actionColour,
        @Setting("setting-button-colour") String settingColour,
        @Setting("irreversible-button-colour") String irreversibleColour,
        @Setting("exit-button-colour") String exitColour,
        @Setting("paging-button-colour") String pagingColour,
        @Setting("waiting-colour") String waitingColour,
        @Setting("label-colour") String labelColour,
        @Setting("value-colour") String valueColour,
        @Setting("key-colour") String keyColour,
        @Setting("success-status-colour") String successColour,
        @Setting("error-status-colour") String errorColour
) {
}
