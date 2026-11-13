package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation;

import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenText;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation.CaseRole;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation.CaseSection;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation.ClosedCasesQuery;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;

import java.util.Map;

/**
 * Text for the case board and each of its lists, which pick their label, title and row by
 * {@link CaseSection}.
 * <p>
 * Every label is a template, so an operator can rename a list without the lists themselves moving.
 */
public class CaseBoardMenuConfig extends ScreenText<CaseBoardMenuSettings> {

    private static final String COUNT = "%count%";

    public CaseBoardMenuConfig(@NotNull CaseBoardMenuSettings settings) {
        super(settings, Map.of());
    }

    /** The board's button into {@code section}, with how many cases it holds. */
    public @NotNull Component sectionLabel(@NotNull CaseSection section, int count) {
        String template = switch (section) {
            case UNCLAIMED -> settings().unclaimedLabel();
            case YOURS -> settings().yoursLabel();
            case OTHERS -> settings().othersLabel();
            case CLOSED -> settings().closedLabel();
        };
        return counted(template, count);
    }

    /** What {@code section} is called in its title, and on the Back button of a screen opened from it. */
    public @NotNull Component sectionSubject(@NotNull CaseSection section) {
        return text(switch (section) {
            case UNCLAIMED -> settings().unclaimedSubjectMiniMessage();
            case YOURS -> settings().yoursSubjectMiniMessage();
            case OTHERS -> settings().othersSubjectMiniMessage();
            case CLOSED -> settings().closedSubjectMiniMessage();
        });
    }

    /**
     * One case's row in {@code section}.
     *
     * @param styled configured fragments inlined before parsing: the status, which carries its own colour
     * @param values runtime values, bound as literal text
     */
    public @NotNull Component entry(@NotNull CaseSection section,
                                    @NotNull Map<String, String> styled,
                                    @NotNull Map<String, String> values) {
        String template = switch (section) {
            case UNCLAIMED -> settings().unclaimedEntryMiniMessage();
            case YOURS -> settings().yoursEntryMiniMessage();
            case OTHERS -> settings().othersEntryMiniMessage();
            case CLOSED -> settings().closedEntryMiniMessage();
        };
        return text(MiniMessageUtil.composeTemplate(template, styled), values);
    }

    /** How many cases a list holds. */
    public @NotNull Component count(int count) {
        return counted(settings().countMiniMessage(), count);
    }

    /** @param find what was typed, bound as literal text */
    public @NotNull Component findUnknownStatus(@NotNull String find) {
        return text(settings().findUnknownStatusMiniMessage(), Map.of("%find%", find));
    }

    /** @param find what was typed, bound as literal text */
    public @NotNull Component findAmbiguousStatus(@NotNull String find) {
        return text(settings().findAmbiguousStatusMiniMessage(), Map.of("%find%", find));
    }

    public @NotNull Component findNoCasesStatus(@NotNull String playerName) {
        return text(settings().findNoCasesStatusMiniMessage(), Map.of("%player_name%", playerName));
    }

    /** What the list of cases naming a player is called. */
    public @NotNull Component foundSubject(@NotNull String playerName) {
        return text(settings().foundSubjectMiniMessage(), Map.of("%player_name%", playerName));
    }

    /** A case that names the player, as {@link #entry} reads one. */
    public @NotNull Component foundEntry(@NotNull Map<String, String> styled, @NotNull Map<String, String> values) {
        return text(MiniMessageUtil.composeTemplate(settings().foundEntryMiniMessage(), styled), values);
    }

    /** What fills {@code %roles%} for one role. */
    public @NotNull String roleText(@NotNull CaseRole role) {
        return switch (role) {
            case VICTIM -> settings().victimRoleText();
            case SUSPECT -> settings().suspectRoleText();
            case DETECTIVE -> settings().detectiveRoleText();
        };
    }

    /** The label of one date option on the Closed list. */
    public @NotNull Component closedPeriodLabel(@NotNull ClosedCasesQuery.Period period) {
        return text(switch (period) {
            case LAST_7_DAYS -> settings().closedPeriod7DaysLabel();
            case LAST_30_DAYS -> settings().closedPeriod30DaysLabel();
            case LAST_90_DAYS -> settings().closedPeriod90DaysLabel();
            case ALL_TIME -> settings().closedPeriodAllLabel();
        });
    }

    /** The label of one result option on the Closed list. */
    public @NotNull Component closedResultLabel(@NotNull ClosedCasesQuery.Result result) {
        return text(switch (result) {
            case SOLVED -> settings().closedResultSolvedLabel();
            case COLD -> settings().closedResultColdLabel();
            case ALL -> settings().closedResultAllLabel();
        });
    }

    /** How many closed cases match, of how many the viewer may see. */
    public @NotNull Component closedCount(int matches, int total) {
        return text(settings().closedCountMiniMessage(),
                Map.of("%matches%", String.valueOf(matches), "%total%", String.valueOf(total)));
    }

    private @NotNull Component counted(@NotNull String template, int count) {
        return text(template, Map.of(COUNT, String.valueOf(count)));
    }
}
