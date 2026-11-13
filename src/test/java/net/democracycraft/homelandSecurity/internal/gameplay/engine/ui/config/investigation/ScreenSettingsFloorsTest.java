package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation;

import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ReasonSettings;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record.VoidChargeConfirmMenuSettings;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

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

        assertThat(settings.suspectHeadDisplayWidth()).isEqualTo(1);
        assertThat(settings.suspectHeadDisplayHeight()).isEqualTo(256);
    }

    @Test
    void aSuspectHeadSizeOutOfRangeReadsAsTheDefault() {
        InvestigationSuspectListMenuSettings settings = suspectList(0, 257);

        assertThat(settings.suspectHeadDisplayWidth()).isEqualTo(20);
        assertThat(settings.suspectHeadDisplayHeight()).isEqualTo(20);
    }

    @Test
    void aWeaponItemSizeOutOfRangeReadsAsTheDefault() {
        assertThat(weaponAttack(32, 48).weaponItemHeight()).isEqualTo(32);
        assertThat(weaponAttack(32, 48).weaponItemWidth()).isEqualTo(48);
        assertThat(weaponAttack(-1, 999).weaponItemHeight()).isEqualTo(20);
        assertThat(weaponAttack(-1, 999).weaponItemWidth()).isEqualTo(20);
    }

    @Test
    void aReasonLengthThatIsNotPositiveReadsAsTheDefault() {
        assertThat(voidCharge(64).reasonInputMaxLength()).isEqualTo(64);
        assertThat(voidCharge(0).reasonInputMaxLength()).isEqualTo(ReasonSettings.DEFAULT_REASON_MAX_LENGTH);
        assertThat(voidCharge(-5).reasonInputMaxLength()).isEqualTo(128);
    }
}
