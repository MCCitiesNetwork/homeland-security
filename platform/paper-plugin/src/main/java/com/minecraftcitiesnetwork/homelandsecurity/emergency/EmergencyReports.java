package com.minecraftcitiesnetwork.homelandsecurity.emergency;

import com.minecraftcitiesnetwork.homelandsecurity.api.emergency.EmergencyReportDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.CaseReference;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.List;

/**
 * Finds an emergency report by what somebody typed.
 * <p>
 * A player is only ever shown a report's reference, such as {@code EB7C-73E3}. So that is what
 * finds it, by the one rule every reference is typed by: {@link CaseReference#matches}, in any case,
 * with or without the hyphen, and by any prefix of four characters or more. The full id finds it
 * too, for a script that has one.
 */
final class EmergencyReports {

    private EmergencyReports() {
    }

    /**
     * @param reports every report on file
     * @param typed   a reference as the list shows it, or a prefix of one, or a report's full id
     * @return every report that answers to that: none, one, or several when a short prefix is
     *         ambiguous. The caller must not take the first of several
     */
    static @NotNull List<EmergencyReportDto> find(@NotNull Collection<EmergencyReportDto> reports, @NotNull String typed) {
        String wanted = typed.strip();
        List<EmergencyReportDto> byId = reports.stream()
                .filter(report -> report.id().toString().equalsIgnoreCase(wanted))
                .toList();
        if (!byId.isEmpty()) {
            return byId;
        }
        return reports.stream()
                .filter(report -> CaseReference.matches(report.id(), wanted))
                .toList();
    }
}
