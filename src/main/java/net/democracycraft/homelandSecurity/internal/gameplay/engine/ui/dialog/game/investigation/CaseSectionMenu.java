package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.gameplay.roles.police.PoliceRole;
import net.democracycraft.homelandSecurity.api.service.dto.EmergencyReportDto;
import net.democracycraft.homelandSecurity.api.util.CaseReference;
import net.democracycraft.homelandSecurity.api.util.DisplayValues;
import net.democracycraft.homelandSecurity.api.util.InvestigationTitles;
import net.democracycraft.homelandSecurity.api.util.PlayerNames;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenText;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.CaseBoardMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.list.ListOption;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.list.ListPage;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.list.ListQuery;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.list.ListRow;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.list.ListScreen;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.list.ListView;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.StatusLine;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.MenuNavigator;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.NavigableMenu;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.StringJoiner;
import java.util.UUID;

/**
 * One section of the case board, on its own screen.
 * <p>
 * Which section it is decides its title and how a row reads. What a row opens for this viewer is
 * {@link CaseBoardRows#mayOpen}.
 */
public class CaseSectionMenu extends ListScreen<Investigation<?, ?>> implements CaseBoardScreen {

    private static final String PERIOD = "period";
    private static final String RESULT = "result";

    private final @NotNull HomelandSecurity plugin;
    private final @NotNull CaseSection section;
    private final @NotNull CaseBoardContents contents;

    private @Nullable Map<UUID, EmergencyReportDto> reportsByCase;

    private CaseSectionMenu(
            @NotNull HomelandSecurity plugin,
            @NotNull Player viewer,
            @NotNull CaseSection section,
            @NotNull CaseBoardContents contents,
            @NotNull ListView view) {
        super(plugin::getDialogStyle, viewer, view);
        this.plugin = plugin;
        this.section = section;
        this.contents = contents;
    }

    /**
     * Opens a section on top of the board, so Back returns there. The section is read from the
     * board's own contents, so the list holds what the button's count promised. A row re-reads its
     * case from the manager when it is clicked.
     */
    static void openFrom(
            @NotNull Player viewer,
            @NotNull HomelandSecurity plugin,
            @NotNull CaseSection section,
            @NotNull CaseBoardContents boardContents) {
        MenuNavigator.open(viewer, new CaseSectionMenu(plugin, viewer, section, boardContents, opening(section)));
    }

    /** What a section opens on: the Closed list shows the last 30 days, solved and cold. */
    private static @NotNull ListView opening(@NotNull CaseSection section) {
        return section == CaseSection.CLOSED
                ? ListView.choosing(PERIOD, ClosedCasesQuery.Period.LAST_30_DAYS.id())
                        .with(RESULT, ClosedCasesQuery.Result.ALL.id())
                : ListView.FIRST;
    }

    /**
     * The same section at another view, over the same contents and the names already looked up for
     * them, so a page turn or a find works out nothing the list has not.
     */
    @Override
    protected @NotNull ListScreen<Investigation<?, ?>> at(@NotNull ListView view) {
        return new CaseSectionMenu(plugin, viewer, section, contents, view);
    }

    /** The section as it stands now, at the same view: a case that has left the board since is gone from it. */
    @Override
    public @NotNull NavigableMenu reopen() {
        return new CaseSectionMenu(plugin, viewer, section, contents.refreshed(viewer, plugin), view);
    }

    @Override
    protected @NotNull Collection<Investigation<?, ?>> items() {
        return contents.casesIn(section);
    }

    @Override
    public boolean permitted(@NotNull Player player) {
        return CaseBoardMenu.mayOpen(player) && section.visibleTo(player);
    }

    @Override
    protected @NotNull ScreenText<?> text() {
        return config();
    }

    @Override
    public @NotNull Component subject() {
        return config().sectionSubject(section);
    }

    @Override
    protected @NotNull Component emptyLine() {
        return config().text(config().settings().emptyMiniMessage());
    }

    @Override
    protected @Nullable Component countLine(@NotNull ListPage<Investigation<?, ?>> page) {
        return section == CaseSection.CLOSED
                ? config().closedCount(page.matches(), page.total())
                : config().count(page.matches());
    }

    @Override
    protected @NotNull Component noMatchesLine() {
        return config().text(config().settings().closedNoMatchesMiniMessage());
    }

    @Override
    protected @Nullable Component findLabel() {
        return section == CaseSection.CLOSED ? config().text(config().settings().closedFindInputLabel()) : null;
    }

    @Override
    protected @NotNull String searchText(@NotNull Investigation<?, ?> investigation) {
        return contents.searchText(investigation);
    }

    /**
     * A find on the Closed list first looks up, off the main thread, the names of everyone named by
     * the cases its period and result keep; the find then reads them from the board's map. A page
     * turn or Apply with no find, or once those names are in, shows at once.
     */
    @Override
    protected void showAt(@NotNull Player player, @NotNull ListScreen<Investigation<?, ?>> next) {
        ListView nextView = ((CaseSectionMenu) next).view;
        Set<UUID> unresolved = section == CaseSection.CLOSED && !nextView.find().isBlank()
                ? contents.unresolvedNames(query(nextView).kept(items()))
                : Set.of();
        replaceAfterLookup(plugin, player, next, unresolved, contents::learn);
    }

    @Override
    protected @NotNull List<ListOption> options() {
        if (section != CaseSection.CLOSED) {
            return List.of();
        }
        CaseBoardMenuConfig config = config();
        List<ListOption.Choice> periods = new ArrayList<>();
        for (ClosedCasesQuery.Period period : ClosedCasesQuery.Period.values()) {
            periods.add(new ListOption.Choice(period.id(), config.closedPeriodLabel(period)));
        }
        List<ListOption.Choice> results = new ArrayList<>();
        for (ClosedCasesQuery.Result result : ClosedCasesQuery.Result.values()) {
            results.add(new ListOption.Choice(result.id(), config.closedResultLabel(result)));
        }
        return List.of(
                new ListOption(PERIOD, config.text(config.settings().closedPeriodInputLabel()), periods),
                new ListOption(RESULT, config.text(config.settings().closedResultInputLabel()), results));
    }

    /** The Closed list is filtered by date and result, then found; the contents hold it newest death first. */
    @Override
    protected @NotNull ListQuery<Investigation<?, ?>> query(@NotNull ListView view) {
        if (section != CaseSection.CLOSED) {
            return super.query(view);
        }
        ClosedCasesQuery.Period period = ClosedCasesQuery.Period.fromId(view.choice(PERIOD))
                .orElse(ClosedCasesQuery.Period.LAST_30_DAYS);
        ClosedCasesQuery.Result result = ClosedCasesQuery.Result.fromId(view.choice(RESULT))
                .orElse(ClosedCasesQuery.Result.ALL);
        return ClosedCasesQuery.of(view.find(), period, result, System.currentTimeMillis(), view.page());
    }

    @Override
    protected @NotNull ListRow row(@NotNull Investigation<?, ?> investigation) {
        Component label = rowLabel(config(), investigation);
        if (!CaseBoardRows.opens(viewer, section)) {
            return ListRow.text(label);
        }
        UUID caseId = investigation.getUniqueIdentifier();
        // The case and the viewer's permissions are read again, since they can change while the
        // screen sits open.
        return ListRow.button(label, (player, _) -> CaseScreens.openById(player, plugin, caseId, _ -> Optional.of(section),
                () -> StatusLine.error(config().text(config().settings().goneStatusMiniMessage()))));
    }

    private @NotNull CaseBoardMenuConfig config() {
        return plugin.getCaseBoardMenuConfig();
    }

    private @NotNull Map<UUID, EmergencyReportDto> reportsByCase() {
        if (reportsByCase == null) {
            Map<UUID, EmergencyReportDto> byCase = new LinkedHashMap<>();
            contents.unclaimedReports().forEach((report, investigation) ->
                    byCase.put(investigation.getUniqueIdentifier(), report));
            reportsByCase = byCase;
        }
        return reportsByCase;
    }

    private @NotNull Component rowLabel(@NotNull CaseBoardMenuConfig config, @NotNull Investigation<?, ?> investigation) {
        Map<String, String> placeholders = new LinkedHashMap<>();
        placeholders.put("%reference%", CaseReference.of(investigation.getUniqueIdentifier()));
        placeholders.put("%title%", InvestigationTitles.display(investigation.getTitle()));
        if (section == CaseSection.OTHERS) {
            placeholders.put("%detectives%", detectiveNames(investigation));
        }
        if (section == CaseSection.YOURS) {
            placeholders.put("%progress%", progressText(investigation));
        }
        if (section == CaseSection.UNCLAIMED) {
            placeholders.put("%age%", ageText(investigation));
        }

        // Styled inlays are composed into the row before it is parsed; bound as values their tags
        // would be shown instead of applied. %status_color% is the bare colour tag.
        Map<String, String> status = Map.of(
                "%status%", DisplayValues.statusMarkup(investigation.getStatus()),
                "%status_color%", DisplayValues.statusColorTag(investigation.getStatus()));

        return config.entry(section, status, placeholders);
    }

    /** How far this viewer has taken their own case, as earned over required. */
    private @NotNull String progressText(@NotNull Investigation<?, ?> investigation) {
        int required = plugin.getInvestigationProgressConfig().progressSolveCase();
        int earned = investigation.getDetectiveProgress(viewer.getUniqueId());
        if (required <= 0) {
            return String.valueOf(earned);
        }
        return Math.min(earned, required) + "/" + required;
    }

    /** How long an unclaimed case has been waiting. */
    private @NotNull String ageText(@NotNull Investigation<?, ?> investigation) {
        EmergencyReportDto report = reportsByCase().get(investigation.getUniqueIdentifier());
        return report == null ? "" : DisplayValues.since(report.createdAtEpochMs());
    }

    private @NotNull String detectiveNames(@NotNull Investigation<?, ?> investigation) {
        StringJoiner joiner = new StringJoiner(", ");
        for (PoliceRole detective : investigation.getDetectives()) {
            joiner.add(PlayerNames.displayName(detective.getUniqueIdentifier()));
        }
        return joiner.toString();
    }
}
