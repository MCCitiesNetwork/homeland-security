package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.settings;

import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.settings.PersonalSetting.CONSENT;
import static net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.settings.PersonalSetting.PERFORMANCE_MODE;
import static net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.settings.PersonalSetting.STEP_ACTION_BAR;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Which settings the Settings screen shows, and what Save changes.
 */
class SettingsRulesTest {

    /** Settings held in a map, with every call to {@code set} written down. */
    private static final class FakeSwitches implements SettingsRules.Switches {

        private final Map<PersonalSetting, Boolean> values = new EnumMap<>(PersonalSetting.class);
        private final List<String> calls = new ArrayList<>();

        FakeSwitches(boolean stepActionBar, boolean consent, boolean performanceMode) {
            values.put(STEP_ACTION_BAR, stepActionBar);
            values.put(CONSENT, consent);
            values.put(PERFORMANCE_MODE, performanceMode);
        }

        @Override
        public boolean value(@NotNull PersonalSetting setting) {
            return values.get(setting);
        }

        @Override
        public void set(@NotNull PersonalSetting setting, boolean on) {
            values.put(setting, on);
            calls.add(setting + "=" + on);
        }
    }

    private static Map<PersonalSetting, Boolean> chosen(boolean stepActionBar, boolean consent, boolean performanceMode) {
        Map<PersonalSetting, Boolean> chosen = new EnumMap<>(PersonalSetting.class);
        chosen.put(STEP_ACTION_BAR, stepActionBar);
        chosen.put(CONSENT, consent);
        chosen.put(PERFORMANCE_MODE, performanceMode);
        return chosen;
    }

    @Test
    @DisplayName("a detective sees all three settings, in order")
    void detectiveSeesAllThree() {
        assertThat(SettingsRules.shown(true)).containsExactly(STEP_ACTION_BAR, CONSENT, PERFORMANCE_MODE);
    }

    @Test
    @DisplayName("a player who may not use /hs steps sees consent and performance mode only")
    void playerSeesTwo() {
        assertThat(SettingsRules.shown(false)).containsExactly(CONSENT, PERFORMANCE_MODE);
    }

    @Test
    @DisplayName("Save changes only the settings whose checkbox differs, and names each new value")
    void savesOnlyWhatChanged() {
        FakeSwitches switches = new FakeSwitches(false, true, false);

        SettingsRules.SaveOutcome outcome = SettingsRules.save(SettingsRules.shown(true),
                chosen(true, true, false), switches, () -> false);

        assertThat(switches.calls).containsExactly("STEP_ACTION_BAR=true");
        assertThat(outcome.changed()).containsExactly(Map.entry(STEP_ACTION_BAR, true));
        assertThat(outcome.consentRefused()).isFalse();
    }

    @Test
    @DisplayName("Save changes every setting that differs, in the screen's order")
    void savesEveryChange() {
        FakeSwitches switches = new FakeSwitches(true, false, true);

        SettingsRules.SaveOutcome outcome = SettingsRules.save(SettingsRules.shown(true),
                chosen(false, true, false), switches, () -> false);

        assertThat(switches.calls).containsExactly("STEP_ACTION_BAR=false", "CONSENT=true", "PERFORMANCE_MODE=false");
        assertThat(outcome.changed().keySet()).containsExactly(STEP_ACTION_BAR, CONSENT, PERFORMANCE_MODE);
    }

    @Test
    @DisplayName("Save with nothing changed calls nothing")
    void nothingChanged() {
        FakeSwitches switches = new FakeSwitches(true, false, true);

        SettingsRules.SaveOutcome outcome = SettingsRules.save(SettingsRules.shown(true),
                chosen(true, false, true), switches, () -> true);

        assertThat(switches.calls).isEmpty();
        assertThat(outcome.changed()).isEmpty();
        assertThat(outcome.consentRefused()).isFalse();
    }

    @Test
    @DisplayName("in a fight, consent is refused and the other changes still apply")
    void consentRefusedInAFight() {
        FakeSwitches switches = new FakeSwitches(false, false, false);

        SettingsRules.SaveOutcome outcome = SettingsRules.save(SettingsRules.shown(false),
                chosen(true, true, true), switches, () -> true);

        assertThat(switches.calls).containsExactly("PERFORMANCE_MODE=true");
        assertThat(switches.value(CONSENT)).isFalse();
        assertThat(outcome.changed()).containsExactly(Map.entry(PERFORMANCE_MODE, true));
        assertThat(outcome.consentRefused()).isTrue();
    }

    @Test
    @DisplayName("the fight is asked about only when consent would change")
    void fightAskedOnlyForConsent() {
        AtomicInteger asked = new AtomicInteger();
        FakeSwitches switches = new FakeSwitches(false, true, false);

        SettingsRules.save(SettingsRules.shown(false), chosen(false, true, true), switches, () -> {
            asked.incrementAndGet();
            return true;
        });

        assertThat(asked).hasValue(0);
        assertThat(switches.calls).containsExactly("PERFORMANCE_MODE=true");
    }

    @Test
    @DisplayName("a setting the player may not change is left alone, whatever the click sent")
    void hiddenSettingIgnored() {
        FakeSwitches switches = new FakeSwitches(false, false, false);

        SettingsRules.SaveOutcome outcome = SettingsRules.save(SettingsRules.shown(false),
                chosen(true, false, false), switches, () -> false);

        assertThat(switches.calls).isEmpty();
        assertThat(outcome.changed()).isEmpty();
    }

    @Test
    @DisplayName("a checkbox missing from the click changes nothing")
    void missingCheckboxIgnored() {
        FakeSwitches switches = new FakeSwitches(false, false, false);

        SettingsRules.SaveOutcome outcome = SettingsRules.save(SettingsRules.shown(true),
                Map.of(PERFORMANCE_MODE, true), switches, () -> false);

        assertThat(switches.calls).containsExactly("PERFORMANCE_MODE=true");
        assertThat(outcome.changed()).containsExactly(Map.entry(PERFORMANCE_MODE, true));
    }
}
