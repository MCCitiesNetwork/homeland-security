package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation;

import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import net.democracycraft.democracyLib.api.dialog.Dialog;
import net.democracycraft.democracyLib.api.dialog.DialogButton;
import net.democracycraft.democracyLib.api.dialog.DialogButtonHandler;
import net.democracycraft.democracyLib.api.dialog.factory.DialogContext;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.gameplay.roles.police.PoliceRole;
import net.democracycraft.homelandSecurity.api.service.dto.EmergencyReportDto;
import net.democracycraft.homelandSecurity.api.util.CaseReference;
import net.democracycraft.homelandSecurity.api.util.DisplayValues;
import net.democracycraft.homelandSecurity.api.util.InvestigationTitles;
import net.democracycraft.homelandSecurity.api.util.PlayerNames;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.CaseBoardMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.HomelandSecurityMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.CaseClaim;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.MenuNavigator;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.NavigableMenu;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.StringJoiner;
import java.util.UUID;

/**
 * One section of the case board, on its own screen.
 * <p>
 * Which section it is decides everything about it: its title, how a row reads, and whether a row
 * leads anywhere. {@link CaseSection#rowsOpen()} is why other detectives' cases are body lines
 * rather than buttons - that section exists to say a case is covered and by whom, so a row that
 * opened it would hand over the very contents the permission stops short of.
 */
@Dialog
public class CaseSectionMenu extends HomelandSecurityMenu<CaseBoardMenuConfig> implements NavigableMenu {

    private final @NotNull HomelandSecurity plugin;
    private final @NotNull Player viewer;
    private final @NotNull CaseSection section;
    private final @NotNull CaseBoardContents contents;
    private final int page;

    private @Nullable Map<UUID, EmergencyReportDto> reportsByCase;

    private CaseSectionMenu(
            @NotNull CaseBoardMenuConfig config,
            @NotNull HomelandSecurity plugin,
            @NotNull Player viewer,
            @NotNull CaseSection section,
            @NotNull CaseBoardContents contents,
            int page) {
        super(config.titled(sectionTitle(config, section, contents.countFor(section))));
        this.plugin = plugin;
        this.viewer = viewer;
        this.section = section;
        this.contents = contents;
        this.page = page;
    }

    private static @NotNull Component sectionTitle(
            @NotNull CaseBoardMenuConfig config, @NotNull CaseSection section, int count) {
        Map<String, String> placeholders = Map.of("%count%", String.valueOf(count));

        return switch (section) {
            case UNCLAIMED -> config.getUnclaimedTitle(placeholders);
            case YOURS -> config.getYoursTitle(placeholders);
            case OTHERS -> config.getOthersTitle(placeholders);
            case CLOSED -> config.getClosedTitle(placeholders);
        };
    }

    /** Opens a section on top of the hub, so Back returns there. */
    public static void open(@NotNull Player viewer, @NotNull HomelandSecurity plugin, @NotNull CaseSection section) {
        CaseBoardContents.gather(viewer, plugin).thenAccept(contents ->
                plugin.getServer().getScheduler().runTask(plugin, () -> {
                    if (!viewer.isOnline()) {
                        return;
                    }
                    MenuNavigator.open(viewer, new CaseSectionMenu(
                            plugin.getCaseBoardMenuConfig(), plugin, viewer, section, contents, 0));
                }));
    }

    @Override
    public @NotNull NavigableMenu reopen() {
        return atPage(page);
    }

    /**
     * The same section at another page, re-sorted from the case list as it stands now - a case can
     * be claimed or closed while the screen sits open.
     */
    private @NotNull CaseSectionMenu atPage(int wanted) {
        return new CaseSectionMenu(
                config, plugin, viewer, section, contents.refreshed(viewer, plugin), wanted);
    }

    /** Rows for a section whose cases lead nowhere. */
    @net.democracycraft.democracyLib.api.dialog.DialogBody(id = "rows", order = 1)
    public @Nullable List<DialogBody> readOnlyRows() {
        if (section.rowsOpen()) {
            return null;
        }

        List<DialogBody> rows = new ArrayList<>();
        for (Investigation<?, ?> investigation : pageOfCases()) {
            rows.add(DialogBody.plainMessage(rowLabel(investigation)));
        }
        return rows;
    }

    @net.democracycraft.democracyLib.api.dialog.DialogBody(id = "page_info", order = 2)
    public @Nullable DialogBody pageInfo() {
        if (totalPages() <= 1) {
            return null;
        }
        return DialogBody.plainMessage(config.getPageInfo(Map.of(
                "%current_page%", String.valueOf(page + 1),
                "%total_pages%", String.valueOf(totalPages()))));
    }

    /** Rows for a section whose cases open something. */
    @DialogButton(id = "rows", order = 1)
    public @Nullable List<ActionButton> rowButtons() {
        if (!section.rowsOpen()) {
            return null;
        }

        Map<UUID, EmergencyReportDto> reportsByCase = reportsByCase();

        List<ActionButton> buttons = new ArrayList<>();
        for (Investigation<?, ?> investigation : pageOfCases()) {
            UUID caseId = investigation.getUniqueIdentifier();
            EmergencyReportDto report = reportsByCase.get(caseId);

            buttons.add(ActionButton.builder(rowLabel(investigation))
                    .width(config.getEntryWidth())
                    .action(DialogAction.customClick((_, audience) -> {
                        if (!(audience instanceof Player player)) {
                            return;
                        }
                        if (report != null) {
                            // The row says CLAIM, so it claims. Sending a detective through the
                            // report screen to press a second button made the label a lie.
                            // Closing on success rather than redrawing the list: the case is theirs
                            // now, so the board has nothing left to say, and the claim message
                            // carries the link that opens it.
                            CaseClaim.attempt(player, plugin, caseId, player::closeDialog);
                            return;
                        }
                        Investigation<?, ?> opening = plugin.getInvestigationManager().getInvestigation(caseId);
                        if (opening != null) {
                            InvestigationScreens.open(player, plugin, opening, false);
                        }
                    }, ClickCallback.Options.builder().build()))
                    .build());
        }
        return buttons;
    }

    @DialogButton(id = "previous_page", order = 3)
    public @Nullable ActionButton.Builder previousPageButton() {
        if (page <= 0) return null;

        return ActionButton.builder(config.getPreviousPageButton()).width(config.getPageButtonWidth());
    }

    @DialogButtonHandler(buttonId = "previous_page")
    public void handlePreviousPage(@NotNull DialogContext context) {
        if (!(context.getAudience() instanceof Player player)) return;

        if (page > 0) {
            MenuNavigator.replace(player, atPage(page - 1));
        }
    }

    @DialogButton(id = "next_page", order = 4)
    public @Nullable ActionButton.Builder nextPageButton() {
        if (page >= totalPages() - 1) return null;

        return ActionButton.builder(config.getNextPageButton()).width(config.getPageButtonWidth());
    }

    @DialogButtonHandler(buttonId = "next_page")
    public void handleNextPage(@NotNull DialogContext context) {
        if (!(context.getAudience() instanceof Player player)) return;

        if (page < totalPages() - 1) {
            MenuNavigator.replace(player, atPage(page + 1));
        }
    }

    @DialogButton(id = "back", order = 5)
    public @NotNull ActionButton.Builder backButton() {
        return ActionButton.builder(config.getBackButton()).width(config.getCloseButtonWidth());
    }

    @DialogButtonHandler(buttonId = "back")
    public void handleBack(@NotNull DialogContext context) {
        if (!(context.getAudience() instanceof Player player)) return;

        MenuNavigator.back(player);
    }

    // --- rows ---------------------------------------------------------------------------------

    private @NotNull List<Investigation<?, ?>> cases() {
        return contents.casesIn(section);
    }

    private @NotNull List<Investigation<?, ?>> pageOfCases() {
        List<Investigation<?, ?>> all = cases();
        int perPage = config.getEntriesPerPage();
        int start = page * perPage;
        if (start >= all.size()) {
            return List.of();
        }
        return all.subList(start, Math.min(start + perPage, all.size()));
    }

    private int totalPages() {
        return Math.max(1, (int) Math.ceil((double) cases().size() / config.getEntriesPerPage()));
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

    private @NotNull Component rowLabel(@NotNull Investigation<?, ?> investigation) {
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
        // would be shown instead of applied. %status_color% is the bare colour tag, for rows that
        // say the state by tinting the case name instead of spending width on a status word.
        Map<String, String> status = Map.of(
                "%status%", DisplayValues.statusMarkup(investigation.getStatus()),
                "%status_color%", DisplayValues.statusColorTag(investigation.getStatus()));

        return switch (section) {
            case UNCLAIMED -> config.getUnclaimedEntry(status, placeholders);
            case YOURS -> config.getYoursEntry(status, placeholders);
            case CLOSED -> config.getClosedEntry(status, placeholders);
            case OTHERS -> config.getOthersEntry(status, placeholders);
        };
    }

    /**
     * How far this viewer has taken their own case, as earned over required.
     * <p>
     * A list of titles cannot tell a case that is one clue from solved from one that has not been
     * touched, which is the single thing a detective wants when choosing what to work on next.
     */
    private @NotNull String progressText(@NotNull Investigation<?, ?> investigation) {
        int required = plugin.getInvestigationProgressConfig().getProgressSolveCase();
        int earned = investigation.getDetectiveProgress(viewer.getUniqueId());
        if (required <= 0) {
            return String.valueOf(earned);
        }
        return Math.min(earned, required) + "/" + required;
    }

    /**
     * How long an unclaimed case has been waiting, which is the whole of its triage signal.
     */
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
