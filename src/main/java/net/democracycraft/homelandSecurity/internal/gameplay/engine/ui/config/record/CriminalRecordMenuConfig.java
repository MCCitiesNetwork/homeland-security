package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record;

import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Range;

import java.util.Map;

/**
 * Configuration for the criminal record menu.
 * <p>
 * Available placeholders:
 * <ul>
 *   <li>{@code %player_name%} - The name of the criminal player</li>
 *   <li>{@code %created_at%} - The date/time when the record was created (formatted)</li>
 *   <li>{@code %wanted_level%} - The current wanted level of the player</li>
 *   <li>{@code %involved_count%} - Number of completed investigations where player was perpetrator</li>
 * </ul>
 */
public class CriminalRecordMenuConfig extends RecordMenuConfig {

    private final String wantedLevelLabelMiniMessage;

    private final int wantedLevelLabelWidth;

    private final String involvedInvestigationsLabelMiniMessage;

    private final int involvedInvestigationsLabelWidth;

    private final String outstandingDebtLabelMiniMessage;

    private final int outstandingDebtLabelWidth;

    private final String viewInvestigationsButtonMiniMessage;

    private final int viewInvestigationsButtonWidth;

    public CriminalRecordMenuConfig(
            @NotNull String menuTitleMiniMessage, @Range(from = 1, to = 1024) int menuTitleWidth,
            @NotNull String playerNameMiniMessage, @Range(from = 1, to = 1024) int playerNameWidth,
            @NotNull String createdAtMiniMessage, @Range(from = 1, to = 1024) int createdAtWidth,
            @NotNull String closeButtonMiniMessage, @Range(from = 1, to = 1024) int closeButtonWidth,
            @NotNull String wantedLevelLabelMiniMessage, @Range(from = 1, to = 1024) int wantedLevelLabelWidth,
            @NotNull String involvedInvestigationsLabelMiniMessage, @Range(from = 1, to = 1024) int involvedInvestigationsLabelWidth,
            @NotNull String outstandingDebtLabelMiniMessage, @Range(from = 1, to = 1024) int outstandingDebtLabelWidth,
            @NotNull String viewInvestigationsButtonMiniMessage, @Range(from = 1, to = 1024) int viewInvestigationsButtonWidth,
            @NotNull Map<String, String> placeholders) {
        super(menuTitleMiniMessage, menuTitleWidth, playerNameMiniMessage, playerNameWidth,
                createdAtMiniMessage, createdAtWidth, closeButtonMiniMessage, closeButtonWidth, placeholders);
        this.wantedLevelLabelMiniMessage = wantedLevelLabelMiniMessage;
        this.wantedLevelLabelWidth = wantedLevelLabelWidth;
        this.involvedInvestigationsLabelMiniMessage = involvedInvestigationsLabelMiniMessage;
        this.involvedInvestigationsLabelWidth = involvedInvestigationsLabelWidth;
        this.outstandingDebtLabelMiniMessage = outstandingDebtLabelMiniMessage;
        this.outstandingDebtLabelWidth = outstandingDebtLabelWidth;
        this.viewInvestigationsButtonMiniMessage = viewInvestigationsButtonMiniMessage;
        this.viewInvestigationsButtonWidth = viewInvestigationsButtonWidth;
    }

    public CriminalRecordMenuConfig(@NotNull CriminalRecordMenuSettings settings, @NotNull Map<String, String> placeholders) {
        super(
                settings.menuTitleMiniMessage(),
                settings.menuTitleWidth(),
                settings.playerNameMiniMessage(),
                settings.playerNameWidth(),
                settings.createdAtMiniMessage(),
                settings.createdAtWidth(),
                settings.closeButtonMiniMessage(),
                settings.closeButtonWidth(),
                placeholders
        );
        this.wantedLevelLabelMiniMessage = settings.wantedLevelLabelMiniMessage();
        this.wantedLevelLabelWidth = settings.wantedLevelLabelWidth();
        this.involvedInvestigationsLabelMiniMessage = settings.involvedInvestigationsLabelMiniMessage();
        this.involvedInvestigationsLabelWidth = settings.involvedInvestigationsLabelWidth();
        this.outstandingDebtLabelMiniMessage = settings.outstandingDebtLabelMiniMessage();
        this.outstandingDebtLabelWidth = settings.outstandingDebtLabelWidth();
        this.viewInvestigationsButtonMiniMessage = settings.viewInvestigationsButtonMiniMessage();
        this.viewInvestigationsButtonWidth = settings.viewInvestigationsButtonWidth();
    }

    public @NotNull Component getWantedLevelLabel() {
        return MiniMessageUtil.parseOrPlain(wantedLevelLabelMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getWantedLevelLabelWidth() {
        return wantedLevelLabelWidth;
    }

    public @NotNull Component getInvolvedInvestigationsLabel() {
        return MiniMessageUtil.parseOrPlain(involvedInvestigationsLabelMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getInvolvedInvestigationsLabelWidth() {
        return involvedInvestigationsLabelWidth;
    }

    public @NotNull Component getOutstandingDebtLabel() {
        return MiniMessageUtil.parseOrPlain(outstandingDebtLabelMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getOutstandingDebtLabelWidth() {
        return outstandingDebtLabelWidth >= 1 && outstandingDebtLabelWidth <= 1024 ? outstandingDebtLabelWidth : 280;
    }

    public @NotNull Component getViewInvestigationsButton() {
        return MiniMessageUtil.parseOrPlain(viewInvestigationsButtonMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getViewInvestigationsButtonWidth() {
        return viewInvestigationsButtonWidth;
    }

    public String getMenuTitleMiniMessage() { return menuTitleMiniMessage; }
    public String getPlayerNameMiniMessage() { return playerNameMiniMessage; }
    public String getCreatedAtMiniMessage() { return createdAtMiniMessage; }
    public String getCloseButtonMiniMessage() { return closeButtonMiniMessage; }
    public String getWantedLevelLabelMiniMessage() { return wantedLevelLabelMiniMessage; }
    public String getInvolvedInvestigationsLabelMiniMessage() { return involvedInvestigationsLabelMiniMessage; }
    public String getViewInvestigationsButtonMiniMessage() { return viewInvestigationsButtonMiniMessage; }

}
