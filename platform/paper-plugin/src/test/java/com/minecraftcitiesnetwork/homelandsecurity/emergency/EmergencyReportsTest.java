package com.minecraftcitiesnetwork.homelandsecurity.emergency;

import java.util.List;
import java.util.UUID;
import com.minecraftcitiesnetwork.homelandsecurity.api.emergency.EmergencyReportDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.CaseReference;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * A report is found by what a player was shown. The list prints a reference such as
 * {@code EB7C-73E3}; the command once took only the full id, which no screen and no line ever shows.
 */
class EmergencyReportsTest {

    private static final EmergencyReportDto FIRST = new EmergencyReportDto(
            UUID.fromString("eb7c73e3-1c2d-4e5f-8a9b-0c1d2e3f4a5b"), UUID.fromString("4d124c15-0000-4000-8000-000000000001"),
            UUID.fromString("11111111-2222-4333-8444-555555555555"), 1_795_480_000_123L);
    private static final EmergencyReportDto SECOND = new EmergencyReportDto(
            UUID.fromString("7cb54de5-9a8b-4c7d-8e6f-5a4b3c2d1e0f"), UUID.fromString("8454afa3-0000-4000-8000-000000000002"),
            UUID.fromString("66666666-7777-4888-8999-aaaaaaaaaaaa"), 1_795_480_456_789L);
    private static final List<EmergencyReportDto> REPORTS = List.of(FIRST, SECOND);

    @Test
    @DisplayName("a report is found by the reference the list shows")
    void foundByReference() {
        Assertions.assertThat(CaseReference.of(FIRST.id())).isEqualTo("EB7C-73E3");
        Assertions.assertThat(EmergencyReports.find(REPORTS, "EB7C-73E3")).containsExactly(FIRST);
        Assertions.assertThat(EmergencyReports.find(REPORTS, "7CB5-4DE5")).containsExactly(SECOND);
    }

    @Test
    @DisplayName("typed in lower case, without the hyphen, as a prefix or with spaces around, it is the same report")
    void forgivingOfHowItWasTyped() {
        Assertions.assertThat(EmergencyReports.find(REPORTS, "eb7c-73e3")).containsExactly(FIRST);
        Assertions.assertThat(EmergencyReports.find(REPORTS, "eb7c73e3")).containsExactly(FIRST);
        Assertions.assertThat(EmergencyReports.find(REPORTS, "EB7C")).containsExactly(FIRST);
        Assertions.assertThat(EmergencyReports.find(REPORTS, "  7cb5-4de5 ")).containsExactly(SECOND);
    }

    @Test
    @DisplayName("a prefix that fits two reports finds both, so the caller can say so")
    void anAmbiguousPrefixFindsBoth() {
        EmergencyReportDto sibling = new EmergencyReportDto(
                UUID.fromString("eb7c0000-1c2d-4e5f-8a9b-0c1d2e3f4a5b"), UUID.fromString("4d124c15-0000-4000-8000-000000000003"),
                UUID.fromString("11111111-2222-4333-8444-555555555555"), 1_795_480_999_000L);

        Assertions.assertThat(EmergencyReports.find(List.of(FIRST, sibling), "EB7C")).containsExactly(FIRST, sibling);
        Assertions.assertThat(EmergencyReports.find(List.of(FIRST, sibling), "EB7C-73")).containsExactly(FIRST);
    }

    @Test
    @DisplayName("the full id still finds it, for a script that has one")
    void foundByFullId() {
        Assertions.assertThat(EmergencyReports.find(REPORTS, "7cb54de5-9a8b-4c7d-8e6f-5a4b3c2d1e0f")).containsExactly(SECOND);
    }

    @Test
    @DisplayName("a reference no report has finds nothing, and neither does a case's reference or too short a prefix")
    void nothingForAnUnknownReference() {
        Assertions.assertThat(EmergencyReports.find(REPORTS, "F000-0000")).isEmpty();
        Assertions.assertThat(EmergencyReports.find(REPORTS, CaseReference.of(FIRST.investigationId()))).isEmpty();
        Assertions.assertThat(EmergencyReports.find(REPORTS, "EB7")).isEmpty();
        Assertions.assertThat(EmergencyReports.find(REPORTS, "")).isEmpty();
        Assertions.assertThat(EmergencyReports.find(List.of(), "EB7C-73E3")).isEmpty();
    }
}
