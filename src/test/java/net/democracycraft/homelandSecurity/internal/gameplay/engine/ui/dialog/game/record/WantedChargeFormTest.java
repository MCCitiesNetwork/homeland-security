package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record;

import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record.WantedChargeForm.Field;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record.WantedChargeForm.Ready;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record.WantedChargeForm.Refused;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The checks on the File Charges form: which field a bad value is reported against.
 */
class WantedChargeFormTest {

    @Test
    @DisplayName("a filled-in form is ready, with the time in minutes and the fine in cents")
    void readsAFilledInForm() {
        assertThat(WantedChargeForm.check(" Robbery ", " Steve ", "2h", "$420"))
                .isEqualTo(new Ready("Robbery", "Steve", 120, 42_000L));
    }

    @Test
    @DisplayName("a blank reason names the reason")
    void blankReasonNamesTheReason() {
        assertThat(WantedChargeForm.check("  ", "Steve", "30m", "0")).isEqualTo(new Refused(Field.REASON));
    }

    @Test
    @DisplayName("a blank victim names the victim")
    void blankVictimNamesTheVictim() {
        assertThat(WantedChargeForm.check("Robbery", "", "30m", "0")).isEqualTo(new Refused(Field.VICTIM));
    }

    @Test
    @DisplayName("'thirty' for the time names the jail time")
    void unreadableTimeNamesTheJailTime() {
        assertThat(WantedChargeForm.check("Robbery", "Steve", "thirty", "0")).isEqualTo(new Refused(Field.JAIL_TIME));
    }

    @Test
    @DisplayName("part of a minute names the jail time")
    void partOfAMinuteNamesTheJailTime() {
        assertThat(WantedChargeForm.check("Robbery", "Steve", "90s", "0")).isEqualTo(new Refused(Field.JAIL_TIME));
    }

    @Test
    @DisplayName("0 adds no jail time")
    void zeroAddsNoTime() {
        assertThat(WantedChargeForm.check("Robbery", "Steve", " 0 ", "0")).isEqualTo(new Ready("Robbery", "Steve", 0, 0L));
    }

    @Test
    @DisplayName("'9.5' for the fine names the fine")
    void centsNameTheFine() {
        assertThat(WantedChargeForm.check("Robbery", "Steve", "30m", "9.5")).isEqualTo(new Refused(Field.FINE));
    }

    @Test
    @DisplayName("the first field that fails is the one named")
    void namesTheFirstFieldThatFails() {
        assertThat(WantedChargeForm.check("", "Steve", "thirty", "9.5")).isEqualTo(new Refused(Field.REASON));
        assertThat(WantedChargeForm.check("Robbery", "Steve", "thirty", "9.5")).isEqualTo(new Refused(Field.JAIL_TIME));
    }
}
