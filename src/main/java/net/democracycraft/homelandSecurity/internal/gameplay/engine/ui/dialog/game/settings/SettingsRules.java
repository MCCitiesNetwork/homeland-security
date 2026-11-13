package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.settings;

import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;

/**
 * Which settings the Settings screen shows, and what its Save button changes.
 */
public final class SettingsRules {

    private SettingsRules() {
    }

    /** Reads and changes a player's settings, through the same calls their commands make. */
    public interface Switches {

        boolean value(@NotNull PersonalSetting setting);

        void set(@NotNull PersonalSetting setting, boolean on);
    }

    /**
     * What one Save did.
     *
     * @param changed        each setting that changed, with its new value, in the screen's order
     * @param consentRefused whether a change to consent was refused because the player is in a fight
     */
    public record SaveOutcome(@NotNull Map<PersonalSetting, Boolean> changed, boolean consentRefused) {

        public SaveOutcome {
            changed = Collections.unmodifiableMap(new LinkedHashMap<>(changed));
        }
    }

    /**
     * The settings a player may change, in the order the screen lists them. Consent and performance
     * mode take no permission, as their commands take none.
     *
     * @param mayUseStepActionBar whether the player holds {@code /hs steps}'s permission and the step
     *                            system has started
     */
    public static @NotNull List<PersonalSetting> shown(boolean mayUseStepActionBar) {
        List<PersonalSetting> shown = new ArrayList<>(PersonalSetting.values().length);
        for (PersonalSetting setting : PersonalSetting.values()) {
            if (setting != PersonalSetting.STEP_ACTION_BAR || mayUseStepActionBar) {
                shown.add(setting);
            }
        }
        return List.copyOf(shown);
    }

    /**
     * Applies each shown setting whose checkbox differs from its value now. Consent is not changed
     * during a fight, as {@code /hs consent} refuses it then.
     *
     * @param shown    the settings the player may change now
     * @param chosen   what each checkbox held when Save was clicked; a missing one changes nothing
     * @param switches the player's settings
     * @param inFight  whether the player is in a fight, asked only when consent would change
     */
    public static @NotNull SaveOutcome save(@NotNull List<PersonalSetting> shown,
                                            @NotNull Map<PersonalSetting, Boolean> chosen,
                                            @NotNull Switches switches,
                                            @NotNull BooleanSupplier inFight) {
        Map<PersonalSetting, Boolean> changed = new LinkedHashMap<>();
        boolean consentRefused = false;
        for (PersonalSetting setting : shown) {
            Boolean wanted = chosen.get(setting);
            if (wanted == null || wanted == switches.value(setting)) {
                continue;
            }
            if (setting == PersonalSetting.CONSENT && inFight.getAsBoolean()) {
                consentRefused = true;
                continue;
            }
            switches.set(setting, wanted);
            changed.put(setting, wanted);
        }
        return new SaveOutcome(changed, consentRefused);
    }
}
