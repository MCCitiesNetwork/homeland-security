package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.emergency;

import net.democracycraft.democracyLib.api.dialog.factory.DialogConfig;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;

import java.util.Map;

public class EmergencyDetailMenuConfig implements DialogConfig {

    private final String title;

    private final String description;

    private final int descriptionWidth;

    private final String backButton;

    private final String backButtonToolTip;

    private final int backWidth;

    private final String selectInvestigationButton;

    private final String selectInvestigationButtonToolTip;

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

    public EmergencyDetailMenuConfig(@NotNull EmergencyDetailMenuSettings detailMenuConfig) {
        this.title = detailMenuConfig.title();
        this.description = detailMenuConfig.description();
        this.descriptionWidth = detailMenuConfig.descriptionWidth();
        this.backButton = detailMenuConfig.backButton();
        this.backButtonToolTip = detailMenuConfig.backButtonToolTip();
        this.backWidth = detailMenuConfig.backWidth();
        this.selectInvestigationButton = detailMenuConfig.selectInvestigationButton();
        this.selectInvestigationButtonToolTip = detailMenuConfig.selectInvestigationButtonToolTip();
        this.selectInvestigationButtonWidth = detailMenuConfig.selectInvestigationButtonWidth();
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
