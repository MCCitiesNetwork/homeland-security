package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.service.dto.EmergencyReportDto;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * What one viewer may see, sorted into the four sections.
 * <p>
 * Gathered in one pass so the hub's counts and the screen behind each button are built from the
 * same moment. Two passes could disagree - a button reading "Unclaimed (3)" opening a list of two -
 * which is exactly the kind of drift the old two-screen split produced.
 */
public final class CaseBoardContents {

    private final @NotNull Map<EmergencyReportDto, Investigation<?, ?>> unclaimed;
    private final @NotNull List<Investigation<?, ?>> yours;
    private final @NotNull List<Investigation<?, ?>> others;
    private final @NotNull List<Investigation<?, ?>> closed;

    private CaseBoardContents(
            @NotNull Map<EmergencyReportDto, Investigation<?, ?>> unclaimed,
            @NotNull List<Investigation<?, ?>> yours,
            @NotNull List<Investigation<?, ?>> others,
            @NotNull List<Investigation<?, ?>> closed) {
        this.unclaimed = unclaimed;
        this.yours = yours;
        this.others = others;
        this.closed = closed;
    }

    /** Fetches the outstanding reports, then sorts everything the viewer may see. */
    public static @NotNull CompletableFuture<CaseBoardContents> gather(
            @NotNull Player viewer, @NotNull HomelandSecurity plugin) {
        return plugin.getEmergencyManager().getAllReports()
                .thenApply(reports -> sort(viewer, plugin, new ArrayList<>(reports)));
    }

    /** Re-sorts the cases against the reports already fetched, for a redraw that must not block. */
    public @NotNull CaseBoardContents refreshed(@NotNull Player viewer, @NotNull HomelandSecurity plugin) {
        return sort(viewer, plugin, new ArrayList<>(unclaimed.keySet()));
    }

    private static @NotNull CaseBoardContents sort(
            @NotNull Player viewer,
            @NotNull HomelandSecurity plugin,
            @NotNull List<EmergencyReportDto> reports) {
        Map<EmergencyReportDto, Investigation<?, ?>> unclaimed = new LinkedHashMap<>();
        List<Investigation<?, ?>> yours = new ArrayList<>();
        List<Investigation<?, ?>> others = new ArrayList<>();
        List<Investigation<?, ?>> closed = new ArrayList<>();

        for (EmergencyReportDto report : reports) {
            Investigation<?, ?> investigation =
                    plugin.getInvestigationManager().getInvestigation(report.investigationId());
            // A report whose case has since been taken is not unclaimed any more, whatever the
            // report row still says.
            if (investigation != null && investigation.getDetectives().isEmpty()) {
                unclaimed.put(report, investigation);
            }
        }

        boolean seeOthers = CaseSection.OTHERS.visibleTo(viewer);
        boolean seeAllClosed = CaseSection.CLOSED.widenedFor(viewer);

        for (Investigation<?, ?> investigation : plugin.getInvestigationManager().getInvestigations()) {
            boolean mine = investigation.isDetective(viewer.getUniqueId());

            if (investigation.getStatus().isClosed()) {
                if (mine || seeAllClosed) {
                    closed.add(investigation);
                }
            } else if (mine) {
                yours.add(investigation);
            } else if (seeOthers && !investigation.getDetectives().isEmpty()) {
                others.add(investigation);
            }
        }
        return new CaseBoardContents(unclaimed, yours, others, closed);
    }

    public int countFor(@NotNull CaseSection section) {
        return switch (section) {
            case UNCLAIMED -> unclaimed.size();
            case YOURS -> yours.size();
            case OTHERS -> others.size();
            case CLOSED -> closed.size();
        };
    }

    /** The cases in a section, in the order they should be listed. */
    public @NotNull List<Investigation<?, ?>> casesIn(@NotNull CaseSection section) {
        return switch (section) {
            case UNCLAIMED -> new ArrayList<>(unclaimed.values());
            case YOURS -> yours;
            case OTHERS -> others;
            case CLOSED -> closed;
        };
    }

    /** The report a claimable case came from, so its row can open the screen that claims it. */
    public @NotNull Map<EmergencyReportDto, Investigation<?, ?>> unclaimedReports() {
        return unclaimed;
    }

    public boolean isEmpty() {
        return unclaimed.isEmpty() && yours.isEmpty() && others.isEmpty() && closed.isEmpty();
    }
}
