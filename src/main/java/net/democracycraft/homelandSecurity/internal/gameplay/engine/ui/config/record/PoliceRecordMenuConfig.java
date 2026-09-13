package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record;

import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Range;

import java.util.Map;

/**
 * Configuration for the police record menu.
 * <p>
 * Available placeholders:
 * <ul>
 *   <li>{@code %player_name%} - The name of the police officer</li>
 *   <li>{@code %created_at%} - The date/time when the record was created (formatted)</li>
 *   <li>{@code %completed_count%} - Number of completed investigations as detective</li>
 * </ul>
 */
public class PoliceRecordMenuConfig extends RecordMenuConfig {

    private final String completedInvestigationsLabelMiniMessage;

    private final int completedInvestigationsLabelWidth;

    private final String viewInvestigationsButtonMiniMessage;

    private final int viewInvestigationsButtonWidth;

    public PoliceRecordMenuConfig(
            @NotNull String menuTitleMiniMessage, @Range(from = 1, to = 1024) int menuTitleWidth,
            @NotNull String playerNameMiniMessage, @Range(from = 1, to = 1024) int playerNameWidth,
            @NotNull String createdAtMiniMessage, @Range(from = 1, to = 1024) int createdAtWidth,
            @NotNull String closeButtonMiniMessage, @Range(from = 1, to = 1024) int closeButtonWidth,
            @NotNull String completedInvestigationsLabelMiniMessage, @Range(from = 1, to = 1024) int completedInvestigationsLabelWidth,
            @NotNull String viewInvestigationsButtonMiniMessage, @Range(from = 1, to = 1024) int viewInvestigationsButtonWidth,
            @NotNull Map<String, String> placeholders) {
        super(menuTitleMiniMessage, menuTitleWidth, playerNameMiniMessage, playerNameWidth,
                createdAtMiniMessage, createdAtWidth, closeButtonMiniMessage, closeButtonWidth, placeholders);
        this.completedInvestigationsLabelMiniMessage = completedInvestigationsLabelMiniMessage;
        this.completedInvestigationsLabelWidth = completedInvestigationsLabelWidth;
        this.viewInvestigationsButtonMiniMessage = viewInvestigationsButtonMiniMessage;
        this.viewInvestigationsButtonWidth = viewInvestigationsButtonWidth;
    }

    public PoliceRecordMenuConfig(@NotNull PoliceRecordMenuSettings settings, @NotNull Map<String, String> placeholders) {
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
        this.completedInvestigationsLabelMiniMessage = settings.completedInvestigationsLabelMiniMessage();
        this.completedInvestigationsLabelWidth = settings.completedInvestigationsLabelWidth();
        this.viewInvestigationsButtonMiniMessage = settings.viewInvestigationsButtonMiniMessage();
        this.viewInvestigationsButtonWidth = settings.viewInvestigationsButtonWidth();
    }

    public @NotNull Component getCompletedInvestigationsLabel() {
        return MiniMessageUtil.parseOrPlain(completedInvestigationsLabelMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getCompletedInvestigationsLabelWidth() {
        return completedInvestigationsLabelWidth;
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
    public String getCompletedInvestigationsLabelMiniMessage() { return completedInvestigationsLabelMiniMessage; }
    public String getViewInvestigationsButtonMiniMessage() { return viewInvestigationsButtonMiniMessage; }

}
