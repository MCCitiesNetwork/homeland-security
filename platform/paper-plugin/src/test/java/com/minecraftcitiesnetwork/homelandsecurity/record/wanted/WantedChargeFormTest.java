package com.minecraftcitiesnetwork.homelandsecurity.record.wanted;

import com.minecraftcitiesnetwork.homelandsecurity.record.wanted.WantedChargeForm.Field;
import com.minecraftcitiesnetwork.homelandsecurity.record.wanted.WantedChargeForm.Ready;
import com.minecraftcitiesnetwork.homelandsecurity.record.wanted.WantedChargeForm.Refused;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.form.LongestJailTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.assertj.core.api.Assertions;

import java.time.Duration;


/**
 * The checks on the File Charges form: which field a bad value is reported against.
 */
class WantedChargeFormTest {

    /**
     * A limit of 72 hours. This test is of the check at a limit, not of the shipped number:
     * {@code JailTimeLimitTest} reads that from jailing-config.yml.
     */
    private static final LongestJailTime SEVENTY_TWO_HOURS = LongestJailTime.upTo(Duration.ofHours(72));

    @Test
    @DisplayName("under a limit of 72h, 73h names the jail time and nothing is filed")
    void aTimeOverTheLimitNamesTheJailTime() {
        Assertions.assertThat(WantedChargeForm.check("Robbery", "Steve", "73h", "0", SEVENTY_TWO_HOURS))
                .isEqualTo(new Refused(Field.JAIL_TIME));
    }

    @Test
    @DisplayName("under a limit of 72h, the limit itself is taken however it is written")
    void theLimitItselfIsTaken() {
        Assertions.assertThat(WantedChargeForm.check("Robbery", "Steve", "72h", "0", SEVENTY_TWO_HOURS))
                .isEqualTo(new Ready("Robbery", "Steve", 72 * 60, 0L));
        Assertions.assertThat(WantedChargeForm.check("Robbery", "Steve", "3d", "0", SEVENTY_TWO_HOURS))
                .isEqualTo(new Ready("Robbery", "Steve", 72 * 60, 0L));
    }

    @Test
    @DisplayName("under a limit, 0 still adds no jail time")
    void zeroIsTakenUnderALimit() {
        Assertions.assertThat(WantedChargeForm.check("Robbery", "Steve", "0", "0", SEVENTY_TWO_HOURS))
                .isEqualTo(new Ready("Robbery", "Steve", 0, 0L));
    }

    @Test
    @DisplayName("a filled-in form is ready, with the time in minutes and the fine in cents")
    void readsAFilledInForm() {
        Assertions.assertThat(WantedChargeForm.check(" Robbery ", " Steve ", "2h", "$420", LongestJailTime.NONE))
                .isEqualTo(new Ready("Robbery", "Steve", 120, 42_000L));
    }

    @Test
    @DisplayName("a blank reason names the reason")
    void blankReasonNamesTheReason() {
        Assertions.assertThat(WantedChargeForm.check("  ", "Steve", "30m", "0", LongestJailTime.NONE)).isEqualTo(new Refused(Field.REASON));
    }

    @Test
    @DisplayName("a blank victim names the victim")
    void blankVictimNamesTheVictim() {
        Assertions.assertThat(WantedChargeForm.check("Robbery", "", "30m", "0", LongestJailTime.NONE)).isEqualTo(new Refused(Field.VICTIM));
    }

    @Test
    @DisplayName("'thirty' for the time names the jail time")
    void unreadableTimeNamesTheJailTime() {
        Assertions.assertThat(WantedChargeForm.check("Robbery", "Steve", "thirty", "0", LongestJailTime.NONE)).isEqualTo(new Refused(Field.JAIL_TIME));
    }

    @Test
    @DisplayName("part of a minute names the jail time")
    void partOfAMinuteNamesTheJailTime() {
        Assertions.assertThat(WantedChargeForm.check("Robbery", "Steve", "90s", "0", LongestJailTime.NONE)).isEqualTo(new Refused(Field.JAIL_TIME));
    }

    @Test
    @DisplayName("0 adds no jail time")
    void zeroAddsNoTime() {
        Assertions.assertThat(WantedChargeForm.check("Robbery", "Steve", " 0 ", "0", LongestJailTime.NONE)).isEqualTo(new Ready("Robbery", "Steve", 0, 0L));
    }

    @Test
    @DisplayName("'9.5' for the fine names the fine")
    void centsNameTheFine() {
        Assertions.assertThat(WantedChargeForm.check("Robbery", "Steve", "30m", "9.5", LongestJailTime.NONE)).isEqualTo(new Refused(Field.FINE));
    }

    @Test
    @DisplayName("the first field that fails is the one named")
    void namesTheFirstFieldThatFails() {
        Assertions.assertThat(WantedChargeForm.check("", "Steve", "thirty", "9.5", LongestJailTime.NONE)).isEqualTo(new Refused(Field.REASON));
        Assertions.assertThat(WantedChargeForm.check("Robbery", "Steve", "thirty", "9.5", LongestJailTime.NONE)).isEqualTo(new Refused(Field.JAIL_TIME));
    }

    @Test
    @DisplayName("no jail time is no jail time however it is written")
    void noneHoweverWritten() {
        for (String none : new String[] {"0", "0m", "0h", "0d", " 0M ", "00", "0h 0m"}) {
            Assertions.assertThat(WantedChargeForm.check("Robbery", "Steve", none, "0", LongestJailTime.NONE))
                    .as(none)
                    .isEqualTo(new WantedChargeForm.Ready("Robbery", "Steve", 0, 0L));
        }
    }

    @Test
    @DisplayName("a blank jail time is refused, not read as no time")
    void blankJailTimeIsRefused() {
        Assertions.assertThat(WantedChargeForm.check("Robbery", "Steve", "  ", "0", LongestJailTime.NONE))
                .isEqualTo(new Refused(Field.JAIL_TIME));
    }

    @Test
    @DisplayName("text that only starts with a zero is not no jail time")
    void zeroPrefixedIsNotNone() {
        for (String typed : new String[] {"0.5h", "0x", "0 apples"}) {
            Assertions.assertThat(WantedChargeForm.check("Robbery", "Steve", typed, "0", LongestJailTime.NONE))
                    .as(typed)
                    .isEqualTo(new Refused(Field.JAIL_TIME));
        }
    }
}
