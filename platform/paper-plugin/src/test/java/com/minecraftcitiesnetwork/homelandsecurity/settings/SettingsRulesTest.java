package com.minecraftcitiesnetwork.homelandsecurity.settings;

import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.assertj.core.api.Assertions;


/**
 * Which settings the Settings screen shows, and what Save changes.
 */
class SettingsRulesTest {

    /** Settings held in a map, with every call to {@code set} written down. */
    private static final class FakeSwitches implements SettingsRules.Switches {

        private final Map<PersonalSetting, Boolean> values = new EnumMap<>(PersonalSetting.class);
        private final List<String> calls = new ArrayList<>();

        FakeSwitches(boolean stepActionBar, boolean consent, boolean performanceMode) {
            values.put(PersonalSetting.STEP_ACTION_BAR, stepActionBar);
            values.put(PersonalSetting.CONSENT, consent);
            values.put(PersonalSetting.PERFORMANCE_MODE, performanceMode);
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
        chosen.put(PersonalSetting.STEP_ACTION_BAR, stepActionBar);
        chosen.put(PersonalSetting.CONSENT, consent);
        chosen.put(PersonalSetting.PERFORMANCE_MODE, performanceMode);
        return chosen;
    }

    @Test
    @DisplayName("a detective sees all three settings, in order")
    void detectiveSeesAllThree() {
        Assertions.assertThat(SettingsRules.shown(true))
                .containsExactly(PersonalSetting.STEP_ACTION_BAR, PersonalSetting.CONSENT, PersonalSetting.PERFORMANCE_MODE);
    }

    @Test
    @DisplayName("a player who may not use /hs steps sees consent and performance mode only")
    void playerSeesTwo() {
        Assertions.assertThat(SettingsRules.shown(false)).containsExactly(PersonalSetting.CONSENT, PersonalSetting.PERFORMANCE_MODE);
    }

    @Test
    @DisplayName("Save changes only the settings whose checkbox differs, and names each new value")
    void savesOnlyWhatChanged() {
        FakeSwitches switches = new FakeSwitches(false, true, false);

        SettingsRules.SaveOutcome outcome = SettingsRules.save(SettingsRules.shown(true),
                chosen(true, true, false), switches, () -> false);

        Assertions.assertThat(switches.calls).containsExactly("STEP_ACTION_BAR=true");
        Assertions.assertThat(outcome.changed()).containsExactly(Map.entry(PersonalSetting.STEP_ACTION_BAR, true));
        Assertions.assertThat(outcome.consentRefused()).isFalse();
    }

    @Test
    @DisplayName("Save changes every setting that differs, in the screen's order")
    void savesEveryChange() {
        FakeSwitches switches = new FakeSwitches(true, false, true);

        SettingsRules.SaveOutcome outcome = SettingsRules.save(SettingsRules.shown(true),
                chosen(false, true, false), switches, () -> false);

        Assertions.assertThat(switches.calls).containsExactly("STEP_ACTION_BAR=false", "CONSENT=true", "PERFORMANCE_MODE=false");
        Assertions.assertThat(outcome.changed().keySet())
                .containsExactly(PersonalSetting.STEP_ACTION_BAR, PersonalSetting.CONSENT, PersonalSetting.PERFORMANCE_MODE);
    }

    @Test
    @DisplayName("Save with nothing changed calls nothing")
    void nothingChanged() {
        FakeSwitches switches = new FakeSwitches(true, false, true);

        SettingsRules.SaveOutcome outcome = SettingsRules.save(SettingsRules.shown(true),
                chosen(true, false, true), switches, () -> true);

        Assertions.assertThat(switches.calls).isEmpty();
        Assertions.assertThat(outcome.changed()).isEmpty();
        Assertions.assertThat(outcome.consentRefused()).isFalse();
    }

    @Test
    @DisplayName("in a fight, consent is refused and the other changes still apply")
    void consentRefusedInAFight() {
        FakeSwitches switches = new FakeSwitches(false, false, false);

        SettingsRules.SaveOutcome outcome = SettingsRules.save(SettingsRules.shown(false),
                chosen(true, true, true), switches, () -> true);

        Assertions.assertThat(switches.calls).containsExactly("PERFORMANCE_MODE=true");
        Assertions.assertThat(switches.value(PersonalSetting.CONSENT)).isFalse();
        Assertions.assertThat(outcome.changed()).containsExactly(Map.entry(PersonalSetting.PERFORMANCE_MODE, true));
        Assertions.assertThat(outcome.consentRefused()).isTrue();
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

        Assertions.assertThat(asked).hasValue(0);
        Assertions.assertThat(switches.calls).containsExactly("PERFORMANCE_MODE=true");
    }

    @Test
    @DisplayName("a setting the player may not change is left alone, whatever the click sent")
    void hiddenSettingIgnored() {
        FakeSwitches switches = new FakeSwitches(false, false, false);

        SettingsRules.SaveOutcome outcome = SettingsRules.save(SettingsRules.shown(false),
                chosen(true, false, false), switches, () -> false);

        Assertions.assertThat(switches.calls).isEmpty();
        Assertions.assertThat(outcome.changed()).isEmpty();
    }

    @Test
    @DisplayName("a checkbox missing from the click changes nothing")
    void missingCheckboxIgnored() {
        FakeSwitches switches = new FakeSwitches(false, false, false);

        SettingsRules.SaveOutcome outcome = SettingsRules.save(SettingsRules.shown(true),
                Map.of(PersonalSetting.PERFORMANCE_MODE, true), switches, () -> false);

        Assertions.assertThat(switches.calls).containsExactly("PERFORMANCE_MODE=true");
        Assertions.assertThat(outcome.changed()).containsExactly(Map.entry(PersonalSetting.PERFORMANCE_MODE, true));
    }
}
