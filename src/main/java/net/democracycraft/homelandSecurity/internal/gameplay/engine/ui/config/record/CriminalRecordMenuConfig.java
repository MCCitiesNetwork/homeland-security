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
@Configurable(name = "GeneratedCriminalRecordMenuConfig")
public class CriminalRecordMenuConfig extends RecordMenuConfig {

    @ConfigValue(fieldName = "wanted-level-label-minimessage", comment = "Label showing wanted level. Placeholders: %wanted_level%")
    private final String wantedLevelLabelMiniMessage;

    @ConfigValue(fieldName = "wanted-level-label-width", comment = "Width of the wanted level label in pixels")
    private final int wantedLevelLabelWidth;

    @ConfigValue(fieldName = "involved-investigations-label-minimessage", comment = "Label showing investigation count. Placeholders: %involved_count%")
    private final String involvedInvestigationsLabelMiniMessage;

    @ConfigValue(fieldName = "involved-investigations-label-width", comment = "Width of the involved investigations label in pixels")
    private final int involvedInvestigationsLabelWidth;

    @ConfigValue(fieldName = "view-investigations-button-minimessage", comment = "Text for the view investigations button")
    private final String viewInvestigationsButtonMiniMessage;

    @ConfigValue(fieldName = "view-investigations-button-width", comment = "Width of the view investigations button in pixels")
    private final int viewInvestigationsButtonWidth;

    public CriminalRecordMenuConfig(
            @NotNull String menuTitleMiniMessage, @Range(from = 1, to = 1024) int menuTitleWidth,
            @NotNull String playerNameMiniMessage, @Range(from = 1, to = 1024) int playerNameWidth,
            @NotNull String createdAtMiniMessage, @Range(from = 1, to = 1024) int createdAtWidth,
            @NotNull String closeButtonMiniMessage, @Range(from = 1, to = 1024) int closeButtonWidth,
            @NotNull String wantedLevelLabelMiniMessage, @Range(from = 1, to = 1024) int wantedLevelLabelWidth,
            @NotNull String involvedInvestigationsLabelMiniMessage, @Range(from = 1, to = 1024) int involvedInvestigationsLabelWidth,
            @NotNull String viewInvestigationsButtonMiniMessage, @Range(from = 1, to = 1024) int viewInvestigationsButtonWidth,
            @NotNull Map<String, String> placeholders) {
        super(menuTitleMiniMessage, menuTitleWidth, playerNameMiniMessage, playerNameWidth,
                createdAtMiniMessage, createdAtWidth, closeButtonMiniMessage, closeButtonWidth, placeholders);
        this.wantedLevelLabelMiniMessage = wantedLevelLabelMiniMessage;
        this.wantedLevelLabelWidth = wantedLevelLabelWidth;
        this.involvedInvestigationsLabelMiniMessage = involvedInvestigationsLabelMiniMessage;
        this.involvedInvestigationsLabelWidth = involvedInvestigationsLabelWidth;
        this.viewInvestigationsButtonMiniMessage = viewInvestigationsButtonMiniMessage;
        this.viewInvestigationsButtonWidth = viewInvestigationsButtonWidth;
    }

    public CriminalRecordMenuConfig(@NotNull GeneratedCriminalRecordMenuConfig config, @NotNull Map<String, String> placeholders) {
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
        this.wantedLevelLabelMiniMessage = config.getWantedLevelLabelMiniMessage();
        this.wantedLevelLabelWidth = config.getWantedLevelLabelWidth();
        this.involvedInvestigationsLabelMiniMessage = config.getInvolvedInvestigationsLabelMiniMessage();
        this.involvedInvestigationsLabelWidth = config.getInvolvedInvestigationsLabelWidth();
        this.viewInvestigationsButtonMiniMessage = config.getViewInvestigationsButtonMiniMessage();
        this.viewInvestigationsButtonWidth = config.getViewInvestigationsButtonWidth();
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

    public static CriminalRecordMenuConfig createTestConfig() {
        return new CriminalRecordMenuConfig(
                "<red>Criminal Record</red>", 200,
                "<white>Criminal: %player_name%</white>", 200,
                "<gray>Record Created: %created_at%</gray>", 200,
                "<red>Close</red>", 100,
                "<yellow>Wanted Level: %wanted_level%</yellow>", 200,
                "<yellow>Involved Investigations: %involved_count%</yellow>", 200,
                "<green>View Investigations</green>", 150,
                new HashMap<>()
        );
    }
}
