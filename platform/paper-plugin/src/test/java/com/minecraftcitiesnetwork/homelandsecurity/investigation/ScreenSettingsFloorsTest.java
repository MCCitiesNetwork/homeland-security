package com.minecraftcitiesnetwork.homelandsecurity.investigation;

import com.minecraftcitiesnetwork.homelandsecurity.dialog.ReasonSettings;
import com.minecraftcitiesnetwork.homelandsecurity.record.voiding.VoidChargeConfirmMenuSettings;
import org.junit.jupiter.api.Test;

import java.util.List;
import org.assertj.core.api.Assertions;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.detail.InvestigationSuspectListMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.detail.WeaponAttackMenuSettings;


/**
 * The numbers a settings record reads from a file hold the value the plugin uses: a size or length
 * that is out of range reads as its default, so no screen is built from a nonsense one.
 */
class ScreenSettingsFloorsTest {

    private static InvestigationSuspectListMenuSettings suspectList(int width, int height) {
        return new InvestigationSuspectListMenuSettings("a", "s", "n", "t", "b", "c", "e", width, height);
    }

    private static WeaponAttackMenuSettings weaponAttack(int height, int width) {
        return new WeaponAttackMenuSettings("a", "s", "a", "v", "d", "t", "l", "s", "h", List.of(), "w",
                height, width, "n");
    }

    private static VoidChargeConfirmMenuSettings voidCharge(int maxLength) {
        return new VoidChargeConfirmMenuSettings("a", "s", "i", "r", "p", "j", "k", "e", "f", "l", maxLength,
                "m", "c", "v");
    }

    @Test
    void aSuspectHeadSizeInRangeIsKept() {
        InvestigationSuspectListMenuSettings settings = suspectList(1, 256);

        Assertions.assertThat(settings.suspectHeadDisplayWidth()).isEqualTo(1);
        Assertions.assertThat(settings.suspectHeadDisplayHeight()).isEqualTo(256);
    }

    @Test
    void aSuspectHeadSizeOutOfRangeReadsAsTheDefault() {
        InvestigationSuspectListMenuSettings settings = suspectList(0, 257);

        Assertions.assertThat(settings.suspectHeadDisplayWidth()).isEqualTo(20);
        Assertions.assertThat(settings.suspectHeadDisplayHeight()).isEqualTo(20);
    }

    @Test
    void aWeaponItemSizeOutOfRangeReadsAsTheDefault() {
        Assertions.assertThat(weaponAttack(32, 48).weaponItemHeight()).isEqualTo(32);
        Assertions.assertThat(weaponAttack(32, 48).weaponItemWidth()).isEqualTo(48);
        Assertions.assertThat(weaponAttack(-1, 999).weaponItemHeight()).isEqualTo(20);
        Assertions.assertThat(weaponAttack(-1, 999).weaponItemWidth()).isEqualTo(20);
    }

    @Test
    void aReasonLengthThatIsNotPositiveReadsAsTheDefault() {
        Assertions.assertThat(voidCharge(64).reasonInputMaxLength()).isEqualTo(64);
        Assertions.assertThat(voidCharge(0).reasonInputMaxLength()).isEqualTo(ReasonSettings.DEFAULT_REASON_MAX_LENGTH);
        Assertions.assertThat(voidCharge(-5).reasonInputMaxLength()).isEqualTo(128);
    }
}
