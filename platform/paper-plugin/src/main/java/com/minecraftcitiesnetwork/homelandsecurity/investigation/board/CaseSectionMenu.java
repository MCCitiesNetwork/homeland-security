package com.minecraftcitiesnetwork.homelandsecurity.investigation.board;

import com.minecraftcitiesnetwork.homelandsecurity.investigation.InvestigationHost;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.Investigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.role.police.PoliceRole;
import com.minecraftcitiesnetwork.homelandsecurity.api.emergency.EmergencyReportDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.CaseReference;
import com.minecraftcitiesnetwork.homelandsecurity.api.util.DisplayValues;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationTitles;
import com.minecraftcitiesnetwork.homelandsecurity.api.profile.PlayerNames;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenText;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.list.ListOption;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.list.ListPage;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.list.ListQuery;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.list.ListRow;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.list.ListScreen;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.list.ListView;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.StatusLine;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.MenuNavigator;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.NavigableMenu;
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
import com.minecraftcitiesnetwork.homelandsecurity.investigation.CaseScreens;

/**
 * One section of the case board, on its own screen.
 * <p>
 * Which section it is decides its title and how a row reads. What a row opens for this viewer is
 * {@link CaseBoardRows#mayOpen}.
 */
public class CaseSectionMenu extends ListScreen<Investigation<?, ?>> implements CaseBoardScreen {

    private static final @NotNull String PERIOD = "period";
    private static final @NotNull String RESULT = "result";

    private final @NotNull InvestigationHost plugin;
    private final @NotNull CaseSection section;
    private final @NotNull CaseBoardContents contents;

    private @Nullable Map<UUID, EmergencyReportDto> reportsByCase;

    private CaseSectionMenu(
            @NotNull InvestigationHost plugin,
            @NotNull Player viewer,
            @NotNull CaseSection section,
            @NotNull CaseBoardContents contents,
            @NotNull ListView view) {
        super(plugin::dialogStyle, viewer, view);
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
            @NotNull InvestigationHost plugin,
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
    protected @NotNull Optional<Component> countLine(@NotNull ListPage<Investigation<?, ?>> page) {
        return Optional.of(section == CaseSection.CLOSED
                ? config().closedCount(page.matches(), page.total())
                : config().count(page.matches()));
    }

    @Override
    protected @NotNull Component noMatchesLine() {
        return config().text(config().settings().closedNoMatchesMiniMessage());
    }

    @Override
    protected @NotNull Optional<Component> findLabel() {
        return section == CaseSection.CLOSED
                ? Optional.of(config().text(config().settings().closedFindInputLabel())) : Optional.empty();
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
        UUID caseId = investigation.uniqueIdentifier();
        // The case and the viewer's permissions are read again, since they can change while the
        // screen sits open.
        return ListRow.button(label, (player, _) -> CaseScreens.openById(player, plugin, caseId, _ -> Optional.of(section),
                () -> StatusLine.error(config().text(config().settings().goneStatusMiniMessage()))));
    }

    private @NotNull CaseBoardMenuConfig config() {
        return plugin.caseBoardMenuConfig();
    }

    private @NotNull Map<UUID, EmergencyReportDto> reportsByCase() {
        if (reportsByCase == null) {
            Map<UUID, EmergencyReportDto> byCase = new LinkedHashMap<>();
            contents.unclaimedReports().forEach((report, investigation) ->
                    byCase.put(investigation.uniqueIdentifier(), report));
            reportsByCase = byCase;
        }
        return reportsByCase;
    }

    private @NotNull Component rowLabel(@NotNull CaseBoardMenuConfig config, @NotNull Investigation<?, ?> investigation) {
        Map<String, String> placeholders = new LinkedHashMap<>();
        placeholders.put("%reference%", CaseReference.label(investigation.uniqueIdentifier()));
        placeholders.put("%title%", InvestigationTitles.display(investigation.title()));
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
                "%status%", DisplayValues.statusMarkup(investigation.status()),
                "%status_color%", DisplayValues.statusColorTag(investigation.status()));

        return config.entry(section, status, placeholders);
    }

    /** How far this viewer has taken their own case, as earned over required. */
    private @NotNull String progressText(@NotNull Investigation<?, ?> investigation) {
        int required = plugin.investigationProgressConfig().progressSolveCase();
        int earned = investigation.getDetectiveProgress(viewer.getUniqueId());
        if (required <= 0) {
            return String.valueOf(earned);
        }
        return Math.min(earned, required) + "/" + required;
    }

    /** How long an unclaimed case has been waiting. */
    private @NotNull String ageText(@NotNull Investigation<?, ?> investigation) {
        EmergencyReportDto report = reportsByCase().get(investigation.uniqueIdentifier());
        return report == null ? "" : DisplayValues.since(report.createdAtEpochMs());
    }

    private @NotNull String detectiveNames(@NotNull Investigation<?, ?> investigation) {
        StringJoiner joiner = new StringJoiner(", ");
        for (PoliceRole detective : investigation.detectives()) {
            joiner.add(PlayerNames.displayName(detective.uniqueIdentifier()));
        }
        return joiner.toString();
    }
}
