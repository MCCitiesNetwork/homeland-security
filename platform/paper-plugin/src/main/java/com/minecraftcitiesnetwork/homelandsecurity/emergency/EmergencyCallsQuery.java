package com.minecraftcitiesnetwork.homelandsecurity.emergency;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.CaseReference;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.list.ListQuery;
import org.jetbrains.annotations.NotNull;

import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * The order of the Emergency calls list and the values a row shows.
 */
public final class EmergencyCallsQuery {

    /** The most recent call first. Two calls made in the same millisecond keep a fixed order. */
    public static final @NotNull Comparator<EmergencyCall> NEWEST_FIRST = Comparator
            .comparingLong(EmergencyCall::reportedAtEpochMs).reversed()
            .thenComparing(EmergencyCall::reportId);

    private EmergencyCallsQuery() {
    }

    /** One page of the list, newest first. It has no find box and no filters. */
    public static @NotNull ListQuery<EmergencyCall> of(int page) {
        return new ListQuery<>("", List.of(), NEWEST_FIRST, page);
    }

    /**
     * The values one row binds.
     *
     * @param reporterName the reporter's name, as {@code PlayerNames} gives it
     * @param age          how long ago the call was made, as {@code DisplayValues.since} gives it
     */
    public static @NotNull Map<String, String> rowValues(@NotNull EmergencyCall call, @NotNull String reporterName,
                                                         @NotNull String age) {
        return Map.of(
                "%reporter%", reporterName,
                "%world%", call.world(),
                "%x%", String.valueOf(call.x()),
                "%y%", String.valueOf(call.y()),
                "%z%", String.valueOf(call.z()),
                "%age%", age,
                "%report%", CaseReference.label(call.reportId()),
                "%reference%", CaseReference.label(call.caseId()));
    }
}
