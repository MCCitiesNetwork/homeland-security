package com.minecraftcitiesnetwork.homelandsecurity.record.voiding;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.Test;

import java.util.Map;
import org.assertj.core.api.Assertions;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.search.AdminSearchMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.record.audit.AuditEntryMenuConfig;
import com.minecraftcitiesnetwork.homelandsecurity.record.audit.AuditEntryMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.record.audit.AuditSource;


/** What the search, audit and void screens read from their settings. */
class AuditScreenSettingsTest {

    private static String plain(Component component) {
        return PlainTextComponentSerializer.plainText().serialize(component);
    }

    private static AdminSearchMenuSettings search(int playerInputMaxLength) {
        return new AdminSearchMenuSettings("a", "s", "ra", "rs", "m", "p", playerInputMaxLength, "t", "t1", "t2",
                "t3", "r", "r1", "r2", "go", "row", "none", "new", "q", "nf");
    }

    private static AuditEntryMenuSettings audit() {
        return new AuditEntryMenuSettings("AUDIT %player_name%", "+%points% wanted points", "Jailed %date%",
                "m1", "m2", "m3", "i", "a", "c", "none", "n", "e");
    }

    private static VoidedListMenuSettings voided() {
        return new VoidedListMenuSettings("v", "a", "s", "empty", "%kind% %case_reference% %date%%not_cleared%",
                "tip", " (open)", "nobody", "find", "showing", "To review", "Upheld",
                "Not cleared", "All", "matches", "none match", " (upheld)");
    }

    private static VoidHeadingSettings headings() {
        return new VoidHeadingSettings("Case", "Wanted entry", "by hand");
    }

    @Test
    void aPlayerBoxLengthThatIsNotPositiveReadsAsOne() {
        Assertions.assertThat(search(40).playerInputMaxLength()).isEqualTo(40);
        Assertions.assertThat(search(0).playerInputMaxLength()).isEqualTo(1);
        Assertions.assertThat(search(-3).playerInputMaxLength()).isEqualTo(1);
    }

    @Test
    void theAuditSubjectComesFromTheEntryItWasOpenedFrom() {
        AuditEntryMenuConfig config = new AuditEntryMenuConfig(audit(), Map.of("%player_name%", "Alex"));

        Assertions.assertThat(plain(config.sourceSubject(AuditSource.wanted(3)))).isEqualTo("+3 wanted points");
        Assertions.assertThat(plain(config.sourceSubject(AuditSource.jailed("Mon")))).isEqualTo("Jailed Mon");
        Assertions.assertThat(plain(config.area())).isEqualTo("AUDIT Alex");
    }

    @Test
    void aVoidIsNamedByItsKindAndCaseOrByHand() {
        VoidHeadingSettings settings = headings();

        Assertions.assertThat(settings.heading(VoidKind.CASE, "F524"))
                .containsEntry("%kind%", "Case").containsEntry("%case_reference%", "F524");
        Assertions.assertThat(settings.heading(VoidKind.CHARGE, "F524")).containsEntry("%kind%", "Wanted entry");
        // A charge filed by hand has no case: the screens hand the filed-by-hand text in its place.
        Assertions.assertThat(plain(new VoidedListMenuConfig(voided(), settings).rowLabel(VoidKind.CHARGE, "today", true, false)))
                .isEqualTo("Wanted entry by hand today");
        VoidDetailMenuSettings detail = new VoidDetailMenuSettings("%kind% %case_reference%", "s", "b", "c", "n", "rc", "rn", "g",
                "np", "ns", "nr", "o", "r", "cl", "d", "cs", "u", "us", "ut");
        Assertions.assertThat(plain(new VoidDetailMenuConfig(detail, settings, VoidKind.CHARGE).area())).isEqualTo("Wanted entry by hand");
        ReinstateVoidConfirmMenuSettings reinstate = new ReinstateVoidConfirmMenuSettings("%kind% %case_reference%", "s", "i", "c",
                "n", "cn", "cc", "ca", "Case to reinstate", "Entry to reinstate", "nr", "l", "rs");
        Assertions.assertThat(plain(new ReinstateVoidConfirmMenuConfig(reinstate, settings, VoidKind.CHARGE).area()))
                .as("the reinstate screen words the kind itself").isEqualTo("Entry to reinstate by hand");
    }

    @Test
    void aVoidRowMarksRecordsThatAreNotCleared() {
        VoidedListMenuConfig config = new VoidedListMenuConfig(voided(), headings());

        Assertions.assertThat(plain(config.rowLabel(VoidKind.CASE, "F524", "today", false, false)))
                .isEqualTo("Case F524 today (open)");
        Assertions.assertThat(plain(config.rowLabel(VoidKind.CASE, "F524", "today", true, false))).isEqualTo("Case F524 today");
    }

    @Test
    void aVoidRowEndsWithTheUpheldMarkerOnceUpheld() {
        VoidedListMenuConfig config = new VoidedListMenuConfig(voided(), headings());

        Assertions.assertThat(plain(config.rowLabel(VoidKind.CASE, "F524", "today", true, true)))
                .isEqualTo("Case F524 today (upheld)");
    }

    @Test
    void everyShowingOptionHasItsOwnLabel() {
        VoidedListMenuConfig config = new VoidedListMenuConfig(voided(), headings());

        Assertions.assertThat(plain(config.showingLabel(VoidShowing.TO_REVIEW))).isEqualTo("To review");
        Assertions.assertThat(plain(config.showingLabel(VoidShowing.UPHELD))).isEqualTo("Upheld");
        Assertions.assertThat(plain(config.showingLabel(VoidShowing.RECORDS_NOT_CLEARED))).isEqualTo("Not cleared");
        Assertions.assertThat(plain(config.showingLabel(VoidShowing.ALL))).isEqualTo("All");
    }
}
