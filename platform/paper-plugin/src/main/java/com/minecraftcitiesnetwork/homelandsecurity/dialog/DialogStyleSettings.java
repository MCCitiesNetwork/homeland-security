package com.minecraftcitiesnetwork.homelandsecurity.dialog;

import org.jetbrains.annotations.NotNull;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/dialog-style.yml}, as Configurate reads them.
 * {@link DialogStyle} is built from this and is what the plugin uses; what each setting does is
 * written above it in the file.
 */
@ConfigSerializable
public record DialogStyleSettings(
        @Setting("button-width-px") int buttonWidthPx,
        @Setting("body-width") int bodyWidth,
        @Setting("list-page-size") int listPageSize,
        @Setting("close-label") @Required @NotNull String closeLabel,
        @Setting("cancel-label") @Required @NotNull String cancelLabel,
        @Setting("back-label-prefix") @Required @NotNull String backLabelPrefix,
        @Setting("previous-page-label") @Required @NotNull String previousPageLabel,
        @Setting("next-page-label") @Required @NotNull String nextPageLabel,
        @Setting("apply-label") @Required @NotNull String applyLabel,
        @Setting("page-info") @Required @NotNull String pageInfo,
        @Setting("page-input-label") @Required @NotNull String pageInputLabel,
        @Setting("bad-page-status") @Required @NotNull String badPageStatus,
        @Setting("loading-title") @Required @NotNull String loadingTitle,
        @Setting("loading-text") @Required @NotNull String loadingText,
        @Setting("load-failed-status") @Required @NotNull String loadFailedStatus,
        @Setting("action-failed-status") @Required @NotNull String actionFailedStatus,
        @Setting("not-ready-status") @Required @NotNull String notReadyStatus,
        @Setting("case-gone-status") @Required @NotNull String caseGoneStatus,
        @Setting("open-colour") @Required @NotNull String openColour,
        @Setting("screen-button-colour") @Required @NotNull String screenButtonColour,
        @Setting("action-button-colour") @Required @NotNull String actionColour,
        @Setting("setting-button-colour") @Required @NotNull String settingColour,
        @Setting("irreversible-button-colour") @Required @NotNull String irreversibleColour,
        @Setting("exit-button-colour") @Required @NotNull String exitColour,
        @Setting("page-turn-button-colour") @Required @NotNull String pageTurnButtonColour,
        @Setting("waiting-colour") @Required @NotNull String waitingColour,
        @Setting("label-colour") @Required @NotNull String labelColour,
        @Setting("value-colour") @Required @NotNull String valueColour,
        @Setting("key-colour") @Required @NotNull String keyColour,
        @Setting("success-status-colour") @Required @NotNull String successColour,
        @Setting("error-status-colour") @Required @NotNull String errorColour
) {
}
