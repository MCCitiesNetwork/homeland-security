package com.minecraftcitiesnetwork.homelandsecurity.investigation.board;

import org.jetbrains.annotations.NotNull;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/investigation/case-board-menu.yml}, as Configurate
 * reads them. {@link CaseBoardMenuConfig} is built from this and is what the plugin uses; what each
 * setting does is written above it in the file.
 */
@ConfigSerializable
public record CaseBoardMenuSettings(
        @Setting("title-area") @Required @NotNull String titleArea,
        @Setting("title-subject") @Required @NotNull String titleSubject,
        @Setting("nothing-minimessage") @Required @NotNull String nothingMiniMessage,
        @Setting("unclaimed-label") @Required @NotNull String unclaimedLabel,
        @Setting("yours-label") @Required @NotNull String yoursLabel,
        @Setting("others-label") @Required @NotNull String othersLabel,
        @Setting("closed-label") @Required @NotNull String closedLabel,
        @Setting("unclaimed-subject-minimessage") @Required @NotNull String unclaimedSubjectMiniMessage,
        @Setting("yours-subject-minimessage") @Required @NotNull String yoursSubjectMiniMessage,
        @Setting("others-subject-minimessage") @Required @NotNull String othersSubjectMiniMessage,
        @Setting("closed-subject-minimessage") @Required @NotNull String closedSubjectMiniMessage,
        @Setting("unclaimed-entry-minimessage") @Required @NotNull String unclaimedEntryMiniMessage,
        @Setting("yours-entry-minimessage") @Required @NotNull String yoursEntryMiniMessage,
        @Setting("others-entry-minimessage") @Required @NotNull String othersEntryMiniMessage,
        @Setting("closed-entry-minimessage") @Required @NotNull String closedEntryMiniMessage,
        @Setting("count-minimessage") @Required @NotNull String countMiniMessage,
        @Setting("empty-minimessage") @Required @NotNull String emptyMiniMessage,
        @Setting("find-input-label") @Required @NotNull String findInputLabel,
        @Setting("find-input-max-length") int findInputMaxLength,
        @Setting("find-label") @Required @NotNull String findLabel,
        @Setting("find-blank-status-minimessage") @Required @NotNull String findBlankStatusMiniMessage,
        @Setting("find-unknown-status-minimessage") @Required @NotNull String findUnknownStatusMiniMessage,
        @Setting("find-ambiguous-status-minimessage") @Required @NotNull String findAmbiguousStatusMiniMessage,
        @Setting("find-no-cases-status-minimessage") @Required @NotNull String findNoCasesStatusMiniMessage,
        @Setting("found-subject-minimessage") @Required @NotNull String foundSubjectMiniMessage,
        @Setting("found-entry-minimessage") @Required @NotNull String foundEntryMiniMessage,
        @Setting("victim-role-text") @Required @NotNull String victimRoleText,
        @Setting("suspect-role-text") @Required @NotNull String suspectRoleText,
        @Setting("detective-role-text") @Required @NotNull String detectiveRoleText,
        @Setting("closed-find-input-label") @Required @NotNull String closedFindInputLabel,
        @Setting("closed-period-input-label") @Required @NotNull String closedPeriodInputLabel,
        @Setting("closed-period-7-days-label") @Required @NotNull String closedPeriod7DaysLabel,
        @Setting("closed-period-30-days-label") @Required @NotNull String closedPeriod30DaysLabel,
        @Setting("closed-period-90-days-label") @Required @NotNull String closedPeriod90DaysLabel,
        @Setting("closed-period-all-label") @Required @NotNull String closedPeriodAllLabel,
        @Setting("closed-result-input-label") @Required @NotNull String closedResultInputLabel,
        @Setting("closed-result-solved-label") @Required @NotNull String closedResultSolvedLabel,
        @Setting("closed-result-cold-label") @Required @NotNull String closedResultColdLabel,
        @Setting("closed-result-all-label") @Required @NotNull String closedResultAllLabel,
        @Setting("closed-count-minimessage") @Required @NotNull String closedCountMiniMessage,
        @Setting("closed-no-matches-minimessage") @Required @NotNull String closedNoMatchesMiniMessage,
        @Setting("gone-status-minimessage") @Required @NotNull String goneStatusMiniMessage
) implements ScreenSettings {

    /** A name is up to 16 characters and a reference 9, so a shorter box could not hold one. */
    private static final int MIN_FIND_INPUT_MAX_LENGTH = 16;

    public CaseBoardMenuSettings {
        findInputMaxLength = Math.max(MIN_FIND_INPUT_MAX_LENGTH, findInputMaxLength);
    }
}
