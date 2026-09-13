package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.emergency;

import net.democracycraft.democracyLib.api.dialog.factory.DialogConfig;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;

import java.util.Map;

public class EmergencyReportsMenuConfig implements DialogConfig {

    private final String menuTitle;

    private final String bodyText;

    private final String noReportsText;

    private final String closeButton;

    private final int closeButtonWidth;

    private final int maxTrackingMinutes;

    private final int maxOpenInvestigationsPerDetective;

    private final boolean autoCloseEnabled;

    private final int autoCloseAgeMinutes;

    private final String investigationTooltip;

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
            @NotNull EmergencyReportsMenuSettings generatedEmergencyReportsMenuConfig
    ){
        this.menuTitle = generatedEmergencyReportsMenuConfig.menuTitle();
        this.bodyText = generatedEmergencyReportsMenuConfig.bodyText();
        this.noReportsText = generatedEmergencyReportsMenuConfig.noReportsText();
        this.closeButton = generatedEmergencyReportsMenuConfig.closeButton();
        this.closeButtonWidth = generatedEmergencyReportsMenuConfig.closeButtonWidth();
        this.maxTrackingMinutes = generatedEmergencyReportsMenuConfig.maxTrackingMinutes();
        this.maxOpenInvestigationsPerDetective = generatedEmergencyReportsMenuConfig.maxOpenInvestigationsPerDetective();
        this.autoCloseEnabled = generatedEmergencyReportsMenuConfig.autoCloseEnabled();
        this.autoCloseAgeMinutes = generatedEmergencyReportsMenuConfig.autoCloseAgeMinutes();
        this.investigationTooltip = generatedEmergencyReportsMenuConfig.investigationTooltip();
        this.buttonsWidth = generatedEmergencyReportsMenuConfig.buttonsWidth();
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

