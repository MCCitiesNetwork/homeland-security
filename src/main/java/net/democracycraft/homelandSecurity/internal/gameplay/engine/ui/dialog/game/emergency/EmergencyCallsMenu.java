package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.emergency;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.InvestigationManager;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.service.dto.EmergencyReportDto;
import net.democracycraft.homelandSecurity.api.util.DisplayValues;
import net.democracycraft.homelandSecurity.api.util.PlayerNames;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenText;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.emergency.EmergencyCallsMenuSettings;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation.CaseBoardContents;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation.ClaimCaseConfirmMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.list.ListPage;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.list.ListQuery;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.list.ListRow;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.list.ListScreen;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.list.ListView;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.MenuNavigator;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.Opening;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Every emergency report whose case no detective has claimed, newest first. Each row opens
 * {@link ClaimCaseConfirmMenu} for that case.
 * <p>
 * Which reports are unanswered is decided the way the case board's Unclaimed list decides it, by
 * {@link CaseBoardContents#unclaimed}. The reports are fetched when the list opens; each time the
 * list is drawn they are sorted again against the cases, so a case claimed since is gone.
 */
public class EmergencyCallsMenu extends ListScreen<EmergencyCall> {

    private final @NotNull HomelandSecurity plugin;
    private final @NotNull InvestigationManager cases;
    private final @NotNull List<EmergencyReportDto> reports;
    private final @NotNull ScreenText<EmergencyCallsMenuSettings> text;

    private EmergencyCallsMenu(@NotNull HomelandSecurity plugin, @NotNull Player viewer,
                               @NotNull InvestigationManager cases, @NotNull List<EmergencyReportDto> reports,
                               @NotNull ListView view) {
        super(plugin::getDialogStyle, viewer, view);
        this.plugin = plugin;
        this.cases = cases;
        this.reports = reports;
        this.text = new ScreenText<>(plugin.getEmergencyCallsMenuConfig(), Map.of());
    }

    /**
     * Fetches the reports, then opens the list where {@code placement} says. For {@code /hs calls}
     * and Home. Refused while the cases are still loading.
     */
    public static void open(@NotNull Player viewer, @NotNull HomelandSecurity plugin,
                            @NotNull MenuNavigator.Placement placement) {
        InvestigationManager cases = plugin.findInvestigationManager().orElse(null);
        if (cases == null) {
            MenuNavigator.notReady(plugin, viewer, placement);
            return;
        }
        MenuNavigator.show(plugin, viewer, placement, plugin.getEmergencyManager().getAllReports(),
                reports -> Opening.screen(new EmergencyCallsMenu(plugin, viewer, cases, List.copyOf(reports), ListView.FIRST)));
    }

    /** Every way in needs the detective node: {@code /hs calls} and Home's Emergency Calls. */
    @Override
    public boolean permitted(@NotNull Player player) {
        return HomelandSecurityPermission.DETECTIVE.has(player);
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
    protected @Nullable Component countLine(@NotNull ListPage<EmergencyCall> page) {
        return text.text(text.settings().countMiniMessage(), Map.of("%count%", String.valueOf(page.total())));
    }

    @Override
    protected @NotNull ListRow row(@NotNull EmergencyCall call) {
        Map<String, String> values = EmergencyCallsQuery.rowValues(call,
                PlayerNames.displayName(call.reporterId()), DisplayValues.since(call.reportedAtEpochMs()));
        UUID caseId = call.caseId();
        return ListRow.button(text.text(text.settings().rowMiniMessage(), values),
                (player, _) -> openCall(player, caseId));
    }

    /**
     * Opens the claim screen for the call's case. A case that is gone shows the list again. The
     * claim itself checks whether the case is still free.
     */
    private void openCall(@NotNull Player player, @NotNull UUID caseId) {
        Investigation<?, ?> investigation = cases.getInvestigation(caseId);
        if (investigation == null) {
            MenuNavigator.refresh(player);
            return;
        }
        MenuNavigator.open(player, ClaimCaseConfirmMenu.forCase(plugin, investigation));
    }
}
