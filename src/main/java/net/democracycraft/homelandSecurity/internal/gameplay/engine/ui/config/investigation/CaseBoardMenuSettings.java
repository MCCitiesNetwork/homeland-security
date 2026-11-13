package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation;

import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/investigation/case-board-menu.yml}, as Configurate
 * reads them. {@link CaseBoardMenuConfig} is built from this and is what the plugin uses; what each
 * setting does is written above it in the file.
 */
@ConfigSerializable
public record CaseBoardMenuSettings(
        @Setting("title-area") String titleArea,
        @Setting("title-subject") String titleSubject,
        @Setting("nothing-minimessage") String nothingMiniMessage,
        @Setting("unclaimed-label") String unclaimedLabel,
        @Setting("yours-label") String yoursLabel,
        @Setting("others-label") String othersLabel,
        @Setting("closed-label") String closedLabel,
        @Setting("unclaimed-subject-minimessage") String unclaimedSubjectMiniMessage,
        @Setting("yours-subject-minimessage") String yoursSubjectMiniMessage,
        @Setting("others-subject-minimessage") String othersSubjectMiniMessage,
        @Setting("closed-subject-minimessage") String closedSubjectMiniMessage,
        @Setting("unclaimed-entry-minimessage") String unclaimedEntryMiniMessage,
        @Setting("yours-entry-minimessage") String yoursEntryMiniMessage,
        @Setting("others-entry-minimessage") String othersEntryMiniMessage,
        @Setting("closed-entry-minimessage") String closedEntryMiniMessage,
        @Setting("count-minimessage") String countMiniMessage,
        @Setting("empty-minimessage") String emptyMiniMessage,
        @Setting("find-input-label") String findInputLabel,
        @Setting("find-input-max-length") int findInputMaxLength,
        @Setting("find-label") String findLabel,
        @Setting("find-blank-status-minimessage") String findBlankStatusMiniMessage,
        @Setting("find-unknown-status-minimessage") String findUnknownStatusMiniMessage,
        @Setting("find-ambiguous-status-minimessage") String findAmbiguousStatusMiniMessage,
        @Setting("find-no-cases-status-minimessage") String findNoCasesStatusMiniMessage,
        @Setting("found-subject-minimessage") String foundSubjectMiniMessage,
        @Setting("found-entry-minimessage") String foundEntryMiniMessage,
        @Setting("victim-role-text") String victimRoleText,
        @Setting("suspect-role-text") String suspectRoleText,
        @Setting("detective-role-text") String detectiveRoleText,
        @Setting("closed-find-input-label") String closedFindInputLabel,
        @Setting("closed-period-input-label") String closedPeriodInputLabel,
        @Setting("closed-period-7-days-label") String closedPeriod7DaysLabel,
        @Setting("closed-period-30-days-label") String closedPeriod30DaysLabel,
        @Setting("closed-period-90-days-label") String closedPeriod90DaysLabel,
        @Setting("closed-period-all-label") String closedPeriodAllLabel,
        @Setting("closed-result-input-label") String closedResultInputLabel,
        @Setting("closed-result-solved-label") String closedResultSolvedLabel,
        @Setting("closed-result-cold-label") String closedResultColdLabel,
        @Setting("closed-result-all-label") String closedResultAllLabel,
        @Setting("closed-count-minimessage") String closedCountMiniMessage,
        @Setting("closed-no-matches-minimessage") String closedNoMatchesMiniMessage,
        @Setting("gone-status-minimessage") String goneStatusMiniMessage
) implements ScreenSettings {

    /** A name is up to 16 characters and a reference 9, so a shorter box could not hold one. */
    private static final int MIN_FIND_INPUT_MAX_LENGTH = 16;

    public CaseBoardMenuSettings {
        findInputMaxLength = Math.max(MIN_FIND_INPUT_MAX_LENGTH, findInputMaxLength);
    }
}
