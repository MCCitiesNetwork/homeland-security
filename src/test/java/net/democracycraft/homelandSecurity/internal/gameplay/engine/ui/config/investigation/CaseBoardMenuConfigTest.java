package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation;

import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation.CaseRole;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation.CaseSection;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation.ClosedCasesQuery;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The board's text picks its label, title and row by section, and a row's styled fragments are
 * composed in before its values are bound.
 */
class CaseBoardMenuConfigTest {

    private static final CaseBoardMenuConfig CONFIG = new CaseBoardMenuConfig(new CaseBoardMenuSettings(
            "CASES", "Case board", "Nothing",
            "Unclaimed (%count%)", "Yours (%count%)", "Others (%count%)", "Closed (%count%)",
            "Unclaimed list", "Your list", "Others list", "Closed list",
            "U %title% %age%", "Y %title% %progress%", "O %title% %detectives%", "C %status_color%%title%",
            "Cases: %count%", "Empty",
            "Reference or name", 4, "Find", "Blank", "Unknown %find%", "Ambiguous %find%", "None for %player_name%",
            "Naming %player_name%", "F %title% %roles%", "Victim", "Suspect", "Detective",
            "Closed find", "Date", "7 days", "30 days", "90 days", "Ever", "Result", "Solved", "Cold", "Any",
            "Closed: %matches% of %total%", "No closed match", "Gone"));

    private static String plain(Component component) {
        return PlainTextComponentSerializer.plainText().serialize(component);
    }

    @Test
    void eachSectionHasItsOwnLabelWithTheCountBound() {
        assertThat(plain(CONFIG.sectionLabel(CaseSection.UNCLAIMED, 3))).isEqualTo("Unclaimed (3)");
        assertThat(plain(CONFIG.sectionLabel(CaseSection.YOURS, 4))).isEqualTo("Yours (4)");
        assertThat(plain(CONFIG.sectionLabel(CaseSection.OTHERS, 5))).isEqualTo("Others (5)");
        assertThat(plain(CONFIG.sectionLabel(CaseSection.CLOSED, 6))).isEqualTo("Closed (6)");
    }

    @Test
    void eachSectionHasItsOwnSubject() {
        assertThat(plain(CONFIG.sectionSubject(CaseSection.UNCLAIMED))).isEqualTo("Unclaimed list");
        assertThat(plain(CONFIG.sectionSubject(CaseSection.YOURS))).isEqualTo("Your list");
        assertThat(plain(CONFIG.sectionSubject(CaseSection.OTHERS))).isEqualTo("Others list");
        assertThat(plain(CONFIG.sectionSubject(CaseSection.CLOSED))).isEqualTo("Closed list");
        assertThat(plain(CONFIG.title())).isEqualTo("Case board");
    }

    @Test
    void aRowTakesItsColourFromTheComposedFragmentAndItsValuesAsLiteralText() {
        Component row = CONFIG.entry(CaseSection.CLOSED,
                Map.of("%status_color%", "<green>"),
                Map.of("%title%", "<red>Not markup"));

        assertThat(plain(row)).isEqualTo("C <red>Not markup");
        assertThat(row.children()).anySatisfy(child -> assertThat(child.color()).isEqualTo(NamedTextColor.GREEN));
        assertThat(row.children()).noneSatisfy(child -> assertThat(child.color()).isEqualTo(NamedTextColor.RED));
    }

    @Test
    void theCountLineBindsHowManyCases() {
        assertThat(plain(CONFIG.count(7))).isEqualTo("Cases: 7");
    }

    @Test
    void aFoundRowBindsTheRolesAsLiteralTextAndTheStatusColourAsMarkup() {
        Component row = CONFIG.foundEntry(Map.of("%status_color%", "<green>"), Map.of("%title%", "T", "%roles%", "<b>x"));

        assertThat(plain(row)).isEqualTo("F T <b>x");
    }

    @Test
    void eachRoleHasItsOwnWord() {
        assertThat(CONFIG.roleText(CaseRole.VICTIM)).isEqualTo("Victim");
        assertThat(CONFIG.roleText(CaseRole.SUSPECT)).isEqualTo("Suspect");
        assertThat(CONFIG.roleText(CaseRole.DETECTIVE)).isEqualTo("Detective");
    }

    @Test
    void theClosedListNamesItsOptionsAndHowManyMatch() {
        assertThat(plain(CONFIG.closedPeriodLabel(ClosedCasesQuery.Period.LAST_30_DAYS))).isEqualTo("30 days");
        assertThat(plain(CONFIG.closedResultLabel(ClosedCasesQuery.Result.COLD))).isEqualTo("Cold");
        assertThat(plain(CONFIG.closedCount(2, 9))).isEqualTo("Closed: 2 of 9");
        assertThat(plain(CONFIG.foundSubject("Alder"))).isEqualTo("Naming Alder");
    }

    @Test
    void theFindBoxIsNeverTooShortForAName() {
        assertThat(CONFIG.settings().findInputMaxLength()).isEqualTo(16);
    }
}
