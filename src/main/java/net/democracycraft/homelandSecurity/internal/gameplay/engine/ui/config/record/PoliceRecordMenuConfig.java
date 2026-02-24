package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record;

import net.democracycraft.democracyLib.api.config.ConfigValue;
import net.democracycraft.democracyLib.api.config.Configurable;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Range;

import java.util.HashMap;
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
@Configurable(name = "GeneratedPoliceRecordMenuConfig")
public class PoliceRecordMenuConfig extends RecordMenuConfig {

    @ConfigValue(fieldName = "completed-investigations-label-minimessage", comment = "Label showing completed investigation count. Placeholders: %completed_count%")
    private final String completedInvestigationsLabelMiniMessage;

    @ConfigValue(fieldName = "completed-investigations-label-width", comment = "Width of the completed investigations label in pixels")
    private final int completedInvestigationsLabelWidth;

    @ConfigValue(fieldName = "view-investigations-button-minimessage", comment = "Text for the view investigations button")
    private final String viewInvestigationsButtonMiniMessage;

    @ConfigValue(fieldName = "view-investigations-button-width", comment = "Width of the view investigations button in pixels")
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

    public PoliceRecordMenuConfig(@NotNull GeneratedPoliceRecordMenuConfig config, @NotNull Map<String, String> placeholders) {
        super(
                config.getMenuTitleMiniMessage(),
                config.getMenuTitleWidth(),
                config.getPlayerNameMiniMessage(),
                config.getPlayerNameWidth(),
                config.getCreatedAtMiniMessage(),
                config.getCreatedAtWidth(),
                config.getCloseButtonMiniMessage(),
                config.getCloseButtonWidth(),
                placeholders
        );
        this.completedInvestigationsLabelMiniMessage = config.getCompletedInvestigationsLabelMiniMessage();
        this.completedInvestigationsLabelWidth = config.getCompletedInvestigationsLabelWidth();
        this.viewInvestigationsButtonMiniMessage = config.getViewInvestigationsButtonMiniMessage();
        this.viewInvestigationsButtonWidth = config.getViewInvestigationsButtonWidth();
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

    public static PoliceRecordMenuConfig createTestConfig() {
        return new PoliceRecordMenuConfig(
                "<gold>Police Record</gold>", 200,
                "<white>Officer: %player_name%</white>", 200,
                "<gray>Record Created: %created_at%</gray>", 200,
                "<red>Close</red>", 100,
                "<yellow>Completed Investigations: %completed_count%</yellow>", 200,
                "<green>View Investigations</green>", 150,
                new HashMap<>()
        );
    }
}
