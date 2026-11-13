package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.audit;

import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.audit.AuditSource;
import net.democracycraft.homelandSecurity.internal.gameplay.record.voiding.VoidKind;
import net.democracycraft.homelandSecurity.internal.gameplay.record.voiding.VoidShowing;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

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
        assertThat(search(40).playerInputMaxLength()).isEqualTo(40);
        assertThat(search(0).playerInputMaxLength()).isEqualTo(1);
        assertThat(search(-3).playerInputMaxLength()).isEqualTo(1);
    }

    @Test
    void theAuditSubjectComesFromTheEntryItWasOpenedFrom() {
        AuditEntryMenuConfig config = new AuditEntryMenuConfig(audit(), Map.of("%player_name%", "Alex"));

        assertThat(plain(config.sourceSubject(AuditSource.wanted(3)))).isEqualTo("+3 wanted points");
        assertThat(plain(config.sourceSubject(AuditSource.jailed("Mon")))).isEqualTo("Jailed Mon");
        assertThat(plain(config.area())).isEqualTo("AUDIT Alex");
    }

    @Test
    void aVoidIsNamedByItsKindAndCaseOrByHand() {
        VoidHeadingSettings settings = headings();

        assertThat(settings.heading(VoidKind.CASE, "F524"))
                .containsEntry("%kind%", "Case").containsEntry("%case_reference%", "F524");
        assertThat(settings.heading(VoidKind.CHARGE, null))
                .containsEntry("%kind%", "Wanted entry").containsEntry("%case_reference%", "by hand");
    }

    @Test
    void aVoidRowMarksRecordsThatAreNotCleared() {
        VoidedListMenuConfig config = new VoidedListMenuConfig(voided(), headings());

        assertThat(plain(config.rowLabel(VoidKind.CASE, "F524", "today", false, false)))
                .isEqualTo("Case F524 today (open)");
        assertThat(plain(config.rowLabel(VoidKind.CASE, "F524", "today", true, false))).isEqualTo("Case F524 today");
    }

    @Test
    void aVoidRowEndsWithTheUpheldMarkerOnceUpheld() {
        VoidedListMenuConfig config = new VoidedListMenuConfig(voided(), headings());

        assertThat(plain(config.rowLabel(VoidKind.CASE, "F524", "today", true, true)))
                .isEqualTo("Case F524 today (upheld)");
    }

    @Test
    void everyShowingOptionHasItsOwnLabel() {
        VoidedListMenuConfig config = new VoidedListMenuConfig(voided(), headings());

        assertThat(plain(config.showingLabel(VoidShowing.TO_REVIEW))).isEqualTo("To review");
        assertThat(plain(config.showingLabel(VoidShowing.UPHELD))).isEqualTo("Upheld");
        assertThat(plain(config.showingLabel(VoidShowing.RECORDS_NOT_CLEARED))).isEqualTo("Not cleared");
        assertThat(plain(config.showingLabel(VoidShowing.ALL))).isEqualTo("All");
    }
}
