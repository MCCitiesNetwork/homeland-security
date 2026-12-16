package com.minecraftcitiesnetwork.homelandsecurity.emergency;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.Investigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.emergency.EmergencyReportDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.util.DisplayValues;
import com.minecraftcitiesnetwork.homelandsecurity.api.profile.PlayerNames;
import com.minecraftcitiesnetwork.homelandsecurity.api.permission.HomelandSecurityPermission;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenText;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.board.CaseBoardContents;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.lifecycle.ClaimCaseConfirmMenu;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.list.ListPage;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.list.ListQuery;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.list.ListRow;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.list.ListScreen;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.list.ListView;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.MenuNavigator;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.Opening;
import com.minecraftcitiesnetwork.homelandsecurity.text.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Every emergency report whose case no detective has claimed, newest first. For a detective each
 * row opens {@link ClaimCaseConfirmMenu} for that case; for anybody else a row is plain text.
 * <p>
 * Which reports are unanswered is decided the way the case board's Unclaimed list decides it, by
 * {@link CaseBoardContents#unclaimed}. The reports are fetched when the list opens; each time the
 * list is drawn they are sorted again against the cases, so a case claimed since is gone.
 */
public class EmergencyCallsMenu extends ListScreen<EmergencyCall> {

    /**
     * Who may open the list: a detective, or anybody given {@code emergency.view}. The screen,
     * {@code /hs calls}, {@code /hs emergency list}, {@code /hs emergency view} and Home's Emergency
     * Calls all read it, so whoever reads the list can read each report on it. That
     * node used to open one command and no screen, so somebody given it alone could not see the
     * calls at all. Only a detective's rows open a claim; for anybody else a row is plain text.
     */
    public static final @NotNull List<HomelandSecurityPermission> PERMISSIONS =
            List.of(HomelandSecurityPermission.DETECTIVE, HomelandSecurityPermission.EMERGENCY_REPORT_VIEW);

    private final @NotNull EmergencyHost plugin;
    private final @NotNull InvestigationManager cases;
    private final @NotNull List<EmergencyReportDto> reports;
    private final @NotNull ScreenText<EmergencyCallsMenuSettings> text;

    EmergencyCallsMenu(@NotNull EmergencyHost plugin, @NotNull Player viewer,
                       @NotNull InvestigationManager cases, @NotNull List<EmergencyReportDto> reports,
                       @NotNull ListView view) {
        super(plugin::dialogStyle, viewer, view);
        this.plugin = plugin;
        this.cases = cases;
        this.reports = reports;
        this.text = new ScreenText<>(plugin.emergencyCallsMenuConfig(), Map.of());
    }

    /**
     * Fetches the reports, then opens the list where {@code placement} says. For {@code /hs calls}
     * and Home. Refused while the cases are still loading.
     */
    public static void open(@NotNull Player viewer, @NotNull EmergencyHost plugin,
                            @NotNull MenuNavigator.Placement placement) {
        Optional<InvestigationManager> found = plugin.findInvestigationManager();
        if (found.isEmpty()) {
            MenuNavigator.notReady(plugin, viewer, placement);
            return;
        }
        InvestigationManager cases = found.orElseThrow();
        MenuNavigator.show(plugin, viewer, placement, plugin.emergencyManager().allReports(),
                reports -> Opening.screen(new EmergencyCallsMenu(plugin, viewer, cases, List.copyOf(reports), ListView.FIRST)));
    }

    @Override
    public boolean permitted(@NotNull Player player) {
        return PERMISSIONS.stream().anyMatch(permission -> permission.has(player));
    }

    /** How many of {@code reports} the list would show now. */
    public static int unansweredCount(@NotNull InvestigationManager cases,
                                      @NotNull Collection<EmergencyReportDto> reports) {
        return CaseBoardContents.unclaimed(cases, reports).size();
    }

    @Override
    protected @NotNull Collection<EmergencyCall> items() {
        String unknownWorld = MiniMessageUtil.valueOr(text.settings().unknownWorldText(), "");
        List<EmergencyCall> calls = new ArrayList<>();
        CaseBoardContents.unclaimed(cases, reports).forEach((report, investigation) ->
                calls.add(EmergencyCall.of(report, investigation, unknownWorld)));
        return calls;
    }

    @Override
    protected @NotNull ListScreen<EmergencyCall> at(@NotNull ListView view) {
        return new EmergencyCallsMenu(plugin, viewer, cases, reports, view);
    }

    @Override
    protected @NotNull ListQuery<EmergencyCall> query(@NotNull ListView view) {
        return EmergencyCallsQuery.of(view.page());
    }

    @Override
    protected @NotNull ScreenText<?> text() {
        return text;
    }

    @Override
    protected @NotNull Component emptyLine() {
        return text.text(text.settings().noneMiniMessage());
    }

    @Override
    protected @NotNull Optional<Component> countLine(@NotNull ListPage<EmergencyCall> page) {
        return Optional.of(text.text(text.settings().countMiniMessage(), Map.of("%count%", String.valueOf(page.total()))));
    }

    @Override
    protected @NotNull ListRow row(@NotNull EmergencyCall call) {
        Map<String, String> values = EmergencyCallsQuery.rowValues(call,
                PlayerNames.displayName(call.reporterId()), DisplayValues.since(call.reportedAtEpochMs()));
        Component label = text.text(text.settings().callRowMiniMessage(), values);
        // Claiming is a detective's. Somebody given only emergency.view reads the list, and a row that
        // opened a claim screen with no Claim button would be a dead end, so theirs is plain text.
        if (!HomelandSecurityPermission.DETECTIVE.has(viewer)) {
            return ListRow.text(label);
        }
        UUID caseId = call.caseId();
        return ListRow.button(label,
                (player, _) -> openCall(player, caseId));
    }

    /**
     * Opens the claim screen for the call's case. A case that is gone shows the list again. The
     * claim itself checks whether the case is still free.
     */
    private void openCall(@NotNull Player player, @NotNull UUID caseId) {
        Optional<Investigation<?, ?>> investigation = cases.getInvestigation(caseId);
        if (investigation.isEmpty()) {
            MenuNavigator.refresh(player);
            return;
        }
        MenuNavigator.open(player, ClaimCaseConfirmMenu.forCase(plugin, investigation.orElseThrow()));
    }
}
