package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.emergency;

import net.democracycraft.democracyLib.api.config.ConfigValue;
import net.democracycraft.democracyLib.api.config.Configurable;
import net.democracycraft.democracyLib.api.dialog.factory.DialogConfig;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;

import java.util.Map;

@Configurable(name = "GeneratedEmergencyReportsMenuConfig")
public class EmergencyReportsMenuConfig implements DialogConfig {

    @ConfigValue(fieldName = "menu-title", comment = "Menu title")
    private final String menuTitle;

    @ConfigValue(fieldName = "body-text", comment = "Body text above the list. Placeholders: %count%")
    private final String bodyText;

    @ConfigValue(fieldName = "no-reports-text", comment = "Body text shown instead when nothing is waiting")
    private final String noReportsText;

    @ConfigValue(fieldName = "close-button", comment = "Close button text")
    private final String closeButton;

    @ConfigValue(fieldName = "close-button-width", comment = "Width of the close button in pixels")
    private final int closeButtonWidth;

    @ConfigValue(fieldName = "max-tracking-minutes", comment = "Maximum minutes an investigation remains tracked before auto-closing")
    private final int maxTrackingMinutes;

    @ConfigValue(fieldName = "max-open-investigations-per-detective", comment = "Maximum investigations a detective can have open simultaneously")
    private final int maxOpenInvestigationsPerDetective;

    @ConfigValue(fieldName = "auto-close-enabled", comment = "Whether aged investigations are automatically closed from tracking")
    private final boolean autoCloseEnabled;

    @ConfigValue(fieldName = "auto-close-age-minutes", comment = "Age in minutes after which an investigation is considered stale and auto-closed")
    private final int autoCloseAgeMinutes;

    @ConfigValue(fieldName = "investigation-tooltip", comment = "Tooltip text for investigation buttons on the dialog, placeholders (%investigation-name%)")
    private final String investigationTooltip;

    @ConfigValue(fieldName = "investigation-buttons-width", comment = "The width for the investigation buttons")
    private final int buttonsWidth;

    public EmergencyReportsMenuConfig(
            @NotNull String menuTitle,
            @NotNull String bodyText,
            @NotNull String noReportsText,
            @NotNull String closeButton,
            int closeButtonWidth,
            int maxTrackingMinutes,
            int maxOpenInvestigationsPerDetective,
            boolean autoCloseEnabled,
            int autoCloseAgeMinutes,
            @NotNull String investigationTooltip,
            int buttonsWidth
    ) {
        this.menuTitle = menuTitle;
        this.bodyText = bodyText;
        this.noReportsText = noReportsText;
        this.closeButton = closeButton;
        this.closeButtonWidth = closeButtonWidth;
        this.maxTrackingMinutes = maxTrackingMinutes;
        this.maxOpenInvestigationsPerDetective = maxOpenInvestigationsPerDetective;
        this.autoCloseEnabled = autoCloseEnabled;
        this.autoCloseAgeMinutes = autoCloseAgeMinutes;
        this.investigationTooltip = investigationTooltip;
        this.buttonsWidth = buttonsWidth;
    }

    public EmergencyReportsMenuConfig(
            @NotNull GeneratedEmergencyReportsMenuConfig generatedEmergencyReportsMenuConfig
    ){
        this.menuTitle = generatedEmergencyReportsMenuConfig.getMenuTitle();
        this.bodyText = generatedEmergencyReportsMenuConfig.getBodyText();
        this.noReportsText = generatedEmergencyReportsMenuConfig.getNoReportsText();
        this.closeButton = generatedEmergencyReportsMenuConfig.getCloseButton();
        this.closeButtonWidth = generatedEmergencyReportsMenuConfig.getCloseButtonWidth();
        this.maxTrackingMinutes = generatedEmergencyReportsMenuConfig.getMaxTrackingMinutes();
        this.maxOpenInvestigationsPerDetective = generatedEmergencyReportsMenuConfig.getMaxOpenInvestigationsPerDetective();
        this.autoCloseEnabled = generatedEmergencyReportsMenuConfig.isAutoCloseEnabled();
        this.autoCloseAgeMinutes = generatedEmergencyReportsMenuConfig.getAutoCloseAgeMinutes();
        this.investigationTooltip = generatedEmergencyReportsMenuConfig.getInvestigationTooltip();
        this.buttonsWidth = generatedEmergencyReportsMenuConfig.getButtonsWidth();
    }

    @Override
    public Component title() {
        return MiniMessageUtil.parseOrPlain(menuTitle);
    }

    public Component getBodyText(@NotNull Map<String, String> placeholders) {
        return MiniMessageUtil.parseOrPlain(bodyText, placeholders);
    }

    public Component getNoReportsText() {
        return MiniMessageUtil.parseOrPlain(noReportsText);
    }

    public Component getInvestigationTooltip(@NotNull Map<String, String> placeholders) {
        return MiniMessageUtil.parseOrPlain(investigationTooltip, placeholders);
    }

    public Component getCloseButton() {
        return MiniMessageUtil.parseOrPlain(closeButton);
    }

    public int getCloseButtonWidth() {
        return closeButtonWidth > 0 ? Math.min(closeButtonWidth, 1024) : 180;
    }

    public int getButtonsWidth() {
        return buttonsWidth;
    }

    public int getMaxTrackingMinutes() {
        return maxTrackingMinutes;
    }

    public int getMaxOpenInvestigationsPerDetective() {
        return maxOpenInvestigationsPerDetective;
    }

    public boolean isAutoCloseEnabled() {
        return autoCloseEnabled;
    }

    public int getAutoCloseAgeMinutes() {
        return autoCloseAgeMinutes;
    }
}

