package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.emergency;

import net.democracycraft.democracyLib.api.config.ConfigValue;
import net.democracycraft.democracyLib.api.config.Configurable;
import net.democracycraft.democracyLib.api.dialog.factory.DialogConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.emergency.EmergencyReportsMenu;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;

import java.util.Map;

@Configurable(name = "GeneratedEmergencyDetailMenuConfig")
public class EmergencyDetailMenuConfig implements DialogConfig {

    @ConfigValue(fieldName = "title", comment = "The minimessage title for the emergency detail menu")
    private final String title;

    @ConfigValue(fieldName = "description", comment = "The minimessage description for the emergency detail menu")
    private final String description;

    @ConfigValue(fieldName = "description-width", comment = "The width of the description component")
    private final int descriptionWidth;

    @ConfigValue(fieldName = "back-button", comment = "Button to go to the last menu")
    private final String backButton;

    @ConfigValue(fieldName = "back-button-tooltip", comment = "Button to go to the last menu tooltip")
    private final String backButtonToolTip;

    @ConfigValue(fieldName = "back-width", comment = "The width of the back button component")
    private final int backWidth;

    @ConfigValue(fieldName = "select-investigation-button", comment = "The button to assign yourself to an investigation as a detective")
    private final String selectInvestigationButton;

    @ConfigValue(fieldName = "select-investigation-button-tooltip", comment = "Tooltip for the button to assign yourself to an investigation as a detective")
    private final String selectInvestigationButtonToolTip;

    @ConfigValue(fieldName = "select-investigation-button-width", comment = "The width for the button to assign yourself to an investigation as a detective")
    private final int selectInvestigationButtonWidth;

    public EmergencyDetailMenuConfig(
            @NotNull String title,
            @NotNull String description,
            int descriptionWidth,
            @NotNull String backButton,
            String backButtonToolTip,
            int backWidth,
            @NotNull String selectInvestigationButton,
            @NotNull String selectInvestigationButtonToolTip,
            int selectInvestigationButtonWidth
    ) {
        this.title = title;
        this.description = description;
        this.descriptionWidth = descriptionWidth;
        this.backButton = backButton;
        this.backButtonToolTip = backButtonToolTip;
        this.backWidth = backWidth;
        this.selectInvestigationButton = selectInvestigationButton;
        this.selectInvestigationButtonToolTip = selectInvestigationButtonToolTip;
        this.selectInvestigationButtonWidth = selectInvestigationButtonWidth;
    }

    public EmergencyDetailMenuConfig(@NotNull GeneratedEmergencyDetailMenuConfig detailMenuConfig) {
        this.title = detailMenuConfig.getTitle();
        this.description = detailMenuConfig.getDescription();
        this.descriptionWidth = detailMenuConfig.getDescriptionWidth();
        this.backButton = detailMenuConfig.getBackButton();
        this.backButtonToolTip = detailMenuConfig.getBackButtonToolTip();
        this.backWidth = detailMenuConfig.getBackWidth();
        this.selectInvestigationButton = detailMenuConfig.getSelectInvestigationButton();
        this.selectInvestigationButtonToolTip = detailMenuConfig.getSelectInvestigationButtonToolTip();
        this.selectInvestigationButtonWidth = detailMenuConfig.getSelectInvestigationButtonWidth();
    }

    @Override
    public Component title() {
        return MiniMessageUtil.parseOrPlain(title);
    }

    public @NotNull Component getDescription(@NotNull Map<String, String> placeHolders){
        return MiniMessageUtil.parseOrPlain(description, placeHolders);
    }

    public int getDescriptionWidth(){
        return descriptionWidth;
    }

    public @NotNull Component getBackButton(){
        return MiniMessageUtil.parseOrPlain(backButton);
    }

    public @NotNull Component getBackButtonToolTip(){
        return MiniMessageUtil.parseOrPlain(backButtonToolTip);
    }

    public int getBackWidth(){
        return backWidth;
    }

    public int getSelectInvestigationButtonWidth() {
        return selectInvestigationButtonWidth;
    }

    public @NotNull Component getSelectInvestigationButton() {
        return MiniMessageUtil.parseOrPlain(selectInvestigationButton);
    }

    public @NotNull Component getSelectInvestigationButtonToolTip() {
        return MiniMessageUtil.parseOrPlain(selectInvestigationButtonToolTip);
    }
}
