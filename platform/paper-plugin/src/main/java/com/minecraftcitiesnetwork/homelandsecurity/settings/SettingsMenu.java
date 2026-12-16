package com.minecraftcitiesnetwork.homelandsecurity.settings;

import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.dialog.DialogResponseView;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.step.DetectiveStepManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.permission.HomelandSecurityPermission;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.CombatState;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.DialogStyle;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.Breadcrumb;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.ButtonRole;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.MenuDialogs;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.StatusLine;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.MenuNavigator;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.NavigableMenu;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.Pending;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * The player's own settings: a checkbox for each one they may change, set to its value now, and
 * Save. Save changes each setting through the call its command makes, and the screen is drawn again
 * with a status line naming what changed or what was refused.
 */
public class SettingsMenu implements NavigableMenu {

    private final @NotNull SettingsHost plugin;
    private final @NotNull Player viewer;

    private SettingsMenu(@NotNull SettingsHost plugin, @NotNull Player viewer) {
        this.plugin = plugin;
        this.viewer = viewer;
    }

    /** Opens the screen where {@code placement} says: a fresh trail for {@code /hs settings}, on top for Home. */
    public static void open(@NotNull Player viewer, @NotNull SettingsHost plugin,
                            @NotNull MenuNavigator.Placement placement) {
        MenuNavigator.show(plugin, viewer, placement, Pending.now(new SettingsMenu(plugin, viewer)));
    }

    /** Read as it is now, since {@code /hs reload} swaps the settings. */
    private @NotNull SettingsMenuConfig text() {
        return new SettingsMenuConfig(plugin.settingsMenuConfig(), Map.of("%player_name%", viewer.getName()));
    }

    @Override
    public @NotNull NavigableMenu reopen() {
        return new SettingsMenu(plugin, viewer);
    }

    @Override
    public @NotNull Component subject() {
        SettingsMenuConfig text = text();
        return text.text(text.settings().backSubject());
    }

    @Override
    public @NotNull Dialog render(@NotNull StatusLine status) {
        DialogStyle current = plugin.dialogStyle();
        SettingsMenuConfig text = text();

        Switches switches = new Switches(plugin, viewer);
        List<DialogInput> inputs = new ArrayList<>();
        for (PersonalSetting setting : SettingsRules.shown(switches.mayUseStepActionBar())) {
            inputs.add(DialogInput.bool(setting.inputKey(), text.label(setting))
                    .initial(switches.value(setting))
                    .build());
        }

        return MenuDialogs.screen(
                this,
                current,
                Breadcrumb.title(current, text.area(), text.title()),
                status,
                List.of(),
                inputs,
                List.of(MenuDialogs.button(current, ButtonRole.ACTION, text.text(text.settings().saveLabel()),
                        this::save)),
                MenuDialogs.backExit(current, viewer));
    }

    private void save(@NotNull Player player, @NotNull DialogResponseView response) {
        // Asked again on the click: the permission or the step system may have changed since the
        // screen was drawn.
        Switches switches = new Switches(plugin, player);
        List<PersonalSetting> shown = SettingsRules.shown(switches.mayUseStepActionBar());
        SettingsRules.SaveOutcome outcome = SettingsRules.save(shown, chosen(response, shown), switches,
                () -> CombatState.isInCombat(plugin.fightManager(), plugin.fightLimits(), plugin.plugin().getServer(), player.getUniqueId()));
        MenuNavigator.replace(player, new SettingsMenu(plugin, player), statusOf(outcome));
    }

    /**
     * One line for what Save did. A refused consent leads it in the error colour, followed by
     * whatever else did change.
     */
    private @NotNull StatusLine statusOf(@NotNull SettingsRules.SaveOutcome outcome) {
        SettingsMenuConfig text = text();
        List<Component> parts = new ArrayList<>();
        if (outcome.consentRefused()) {
            parts.add(text.text(text.settings().consentInCombatStatus()));
        }
        outcome.changed().forEach((setting, on) -> parts.add(text.changedStatus(setting, on)));
        if (parts.isEmpty()) {
            return StatusLine.ok(text.text(text.settings().nothingChangedStatus()));
        }
        Component line = Component.join(JoinConfiguration.spaces(), parts);
        return outcome.consentRefused() ? StatusLine.error(line) : StatusLine.ok(line);
    }

    private static @NotNull Map<PersonalSetting, Boolean> chosen(@NotNull DialogResponseView response,
                                                                 @NotNull List<PersonalSetting> shown) {
        Map<PersonalSetting, Boolean> chosen = new EnumMap<>(PersonalSetting.class);
        for (PersonalSetting setting : shown) {
            Boolean value = response.getBoolean(setting.inputKey());
            if (value != null) {
                chosen.put(setting, value);
            }
        }
        return chosen;
    }

    /** One player's settings, read and changed through the calls their commands make. */
    private static final class Switches implements SettingsRules.Switches {

        private final @NotNull SettingsHost plugin;
        private final @NotNull Player player;
        private final @Nullable DetectiveStepManager stepManager;

        private Switches(@NotNull SettingsHost plugin, @NotNull Player player) {
            this.plugin = plugin;
            this.player = player;
            this.stepManager = plugin.findDetectiveStepManager().orElse(null);
        }

        /** Whether the player may use {@code /hs steps on|off} and the step system has started. */
        boolean mayUseStepActionBar() {
            return stepManager != null && HomelandSecurityPermission.DETECTIVE.has(player);
        }

        @Override
        public boolean value(@NotNull PersonalSetting setting) {
            return switch (setting) {
                case STEP_ACTION_BAR -> stepManager != null && stepManager.isActionBarEnabled(player.getUniqueId());
                case CONSENT -> plugin.killConsentManager().hasConsented(player.getUniqueId());
                case PERFORMANCE_MODE -> plugin.performanceModeManager().isEnabled(player.getUniqueId());
            };
        }

        @Override
        public void set(@NotNull PersonalSetting setting, boolean on) {
            switch (setting) {
                case STEP_ACTION_BAR -> {
                    if (stepManager != null) {
                        stepManager.setActionBarEnabled(player, on);
                    }
                }
                case CONSENT -> plugin.killConsentManager().setConsenting(player, on);
                case PERFORMANCE_MODE -> plugin.performanceModeManager().setEnabled(player, on);
            }
        }
    }
}
