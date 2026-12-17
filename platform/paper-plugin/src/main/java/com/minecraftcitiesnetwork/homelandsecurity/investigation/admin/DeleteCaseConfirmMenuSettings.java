package com.minecraftcitiesnetwork.homelandsecurity.investigation.admin;

import org.jetbrains.annotations.NotNull;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/investigation/delete-case-confirm-menu.yml}, as
 * Configurate reads them. {@link DeleteCaseConfirmMenuConfig} is the screen's text, read from this; what each setting does is written above it in the file.
 */
@ConfigSerializable
public record DeleteCaseConfirmMenuSettings(
        @Setting("title-area") @Required @NotNull String titleArea,
        @Setting("title-subject") @Required @NotNull String titleSubject,
        @Setting("question-line") @Required @NotNull String questionLine,
        @Setting("records-erased-line") @Required @NotNull String recordsErasedLine,
        @Setting("kept-sentence-entry") @Required @NotNull String keptSentenceEntry,
        @Setting("fines-line") @Required @NotNull String finesLine,
        @Setting("confirm-label") @Required @NotNull String confirmLabel,
        @Setting("case-deleted-result") @Required @NotNull String caseDeletedResult,
        @Setting("records-failed-result") @Required @NotNull String recordsFailedResult,
        @Setting("rows-failed-result") @Required @NotNull String rowsFailedResult
) implements ScreenSettings {
}
