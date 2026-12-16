package com.minecraftcitiesnetwork.homelandsecurity.record.voiding;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationStatus;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;

/** The Reinstate confirmation says what this case comes back as, not the general rule. */
class ReinstateCaseNoteTest {

    private static final String COLD = "Comes back cold.";
    private static final String AS = "Comes back as %status%.";
    private static final String NOT_KNOWN = "Cold if it was open.";

    private static String plain(Component component) {
        return PlainTextComponentSerializer.plainText().serialize(component);
    }

    private static ReinstateVoidConfirmMenuConfig config(VoidKind kind) {
        ReinstateVoidConfirmMenuSettings settings = new ReinstateVoidConfirmMenuSettings("VOIDED", "Reinstate",
                "info%case_note%", "entry", "none", NOT_KNOWN, COLD, AS, "case", "charge", "no reason", "Reinstate",
                "done");
        return new ReinstateVoidConfirmMenuConfig(settings, new VoidHeadingSettings("Case", "Wanted entry", "by hand"),
                kind, "F524-367B");
    }

    @Test
    void aCaseThatNeededItsSceneComesBackCold() {
        ReinstateVoidConfirmMenuConfig config = config(VoidKind.CASE);

        Assertions.assertThat(plain(config.caseNote(InvestigationStatus.OPEN))).isEqualTo(COLD);
        Assertions.assertThat(plain(config.caseNote(InvestigationStatus.REPORTED))).isEqualTo(COLD);
        Assertions.assertThat(plain(config.caseNote(InvestigationStatus.NOT_REPORTED))).isEqualTo(COLD);
    }

    @Test
    void aSolvedCaseComesBackSolved() {
        String note = plain(config(VoidKind.CASE).caseNote(InvestigationStatus.SOLVED));

        Assertions.assertThat(note).startsWith("Comes back as ").containsIgnoringCase("solved").doesNotContain("%status%");
    }

    @Test
    void aCaseWhoseStatusCouldNotBeReadGetsTheGeneralRule() {
        Assertions.assertThat(plain(config(VoidKind.CASE).caseNoteNotKnown())).isEqualTo(NOT_KNOWN);
    }

    @Test
    void aVoidOfOneWantedEntrySaysNothingAboutACase() {
        ReinstateVoidConfirmMenuConfig config = config(VoidKind.CHARGE);

        Assertions.assertThat(plain(config.caseNote(InvestigationStatus.SOLVED))).isEmpty();
        Assertions.assertThat(plain(config.caseNoteNotKnown())).isEmpty();
    }
}
