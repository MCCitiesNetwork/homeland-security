package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation;

import net.democracycraft.democracyLib.api.config.ConfigValue;
import net.democracycraft.democracyLib.api.config.Configurable;
import net.democracycraft.democracyLib.api.dialog.factory.DialogConfig;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Range;

import java.util.Map;

/**
 * Configuration for the fight detail menu.
 * Shows information about a fight including its attacks.
 * <p>
 * Available placeholders:
 * <ul>
 *   <li>{@code %fight_id%} - The unique identifier of the fight</li>
 *   <li>{@code %fight_start%} - When the fight started</li>
 *   <li>{@code %fight_end%} - When the fight ended</li>
 *   <li>{@code %attack_count%} - Number of attacks in the fight</li>
 *   <li>{@code %involved_players%} - Number of players involved</li>
 *   <li>{@code %investigation_title%} - The title of the parent investigation</li>
 * </ul>
 */
@Configurable(name = "GeneratedFightMenuConfig")
public class FightMenuConfig implements DialogConfig {

    @ConfigValue(fieldName = "menu-title-minimessage", comment = "The title of the fight menu. Placeholders: %fight_id%")
    private final String menuTitleMiniMessage;

    @ConfigValue(fieldName = "menu-title-width", comment = "Width of menu title in pixels")
    private final int menuTitleWidth;

    @ConfigValue(fieldName = "fight-id-minimessage", comment = "Label showing fight ID. Placeholders: %fight_id%")
    private final String fightIdMiniMessage;

    @ConfigValue(fieldName = "fight-id-width", comment = "Width of fight ID label in pixels")
    private final int fightIdWidth;

    @ConfigValue(fieldName = "fight-time-minimessage", comment = "Label showing fight time. Placeholders: %fight_start%, %fight_end%")
    private final String fightTimeMiniMessage;

    @ConfigValue(fieldName = "fight-time-width", comment = "Width of fight time label in pixels")
    private final int fightTimeWidth;

    @ConfigValue(fieldName = "attack-count-minimessage", comment = "Label showing attack count. Placeholders: %attack_count%")
    private final String attackCountMiniMessage;

    @ConfigValue(fieldName = "attack-count-width", comment = "Width of attack count label in pixels")
    private final int attackCountWidth;

    @ConfigValue(fieldName = "involved-players-minimessage", comment = "Label showing involved players. Placeholders: %involved_players%")
    private final String involvedPlayersMiniMessage;

    @ConfigValue(fieldName = "involved-players-width", comment = "Width of involved players label in pixels")
    private final int involvedPlayersWidth;

    @ConfigValue(fieldName = "view-attacks-button-minimessage", comment = "Text for the view attacks button")
    private final String viewAttacksButtonMiniMessage;

    @ConfigValue(fieldName = "view-attacks-button-width", comment = "Width of view attacks button in pixels")
    private final int viewAttacksButtonWidth;

    @ConfigValue(fieldName = "back-button-minimessage", comment = "Text for the back button")
    private final String backButtonMiniMessage;

    @ConfigValue(fieldName = "back-button-width", comment = "Width of back button in pixels")
    private final int backButtonWidth;

    protected final Map<String, String> placeholders;

    public FightMenuConfig(
            @NotNull String menuTitleMiniMessage,
            @Range(from = 1, to = 1024) int menuTitleWidth,
            @NotNull String fightIdMiniMessage,
            @Range(from = 1, to = 1024) int fightIdWidth,
            @NotNull String fightTimeMiniMessage,
            @Range(from = 1, to = 1024) int fightTimeWidth,
            @NotNull String attackCountMiniMessage,
            @Range(from = 1, to = 1024) int attackCountWidth,
            @NotNull String involvedPlayersMiniMessage,
            @Range(from = 1, to = 1024) int involvedPlayersWidth,
            @NotNull String viewAttacksButtonMiniMessage,
            @Range(from = 1, to = 1024) int viewAttacksButtonWidth,
            @NotNull String backButtonMiniMessage,
            @Range(from = 1, to = 1024) int backButtonWidth,
            @NotNull Map<String, String> placeholders) {
        this.menuTitleMiniMessage = menuTitleMiniMessage;
        this.menuTitleWidth = menuTitleWidth;
        this.fightIdMiniMessage = fightIdMiniMessage;
        this.fightIdWidth = fightIdWidth;
        this.fightTimeMiniMessage = fightTimeMiniMessage;
        this.fightTimeWidth = fightTimeWidth;
        this.attackCountMiniMessage = attackCountMiniMessage;
        this.attackCountWidth = attackCountWidth;
        this.involvedPlayersMiniMessage = involvedPlayersMiniMessage;
        this.involvedPlayersWidth = involvedPlayersWidth;
        this.viewAttacksButtonMiniMessage = viewAttacksButtonMiniMessage;
        this.viewAttacksButtonWidth = viewAttacksButtonWidth;
        this.backButtonMiniMessage = backButtonMiniMessage;
        this.backButtonWidth = backButtonWidth;
        this.placeholders = placeholders;
    }

    public FightMenuConfig(@NotNull GeneratedFightMenuConfig config, @NotNull Map<String, String> placeholders) {
        this(
                config.getMenuTitleMiniMessage(),
                config.getMenuTitleWidth(),
                config.getFightIdMiniMessage(),
                config.getFightIdWidth(),
                config.getFightTimeMiniMessage(),
                config.getFightTimeWidth(),
                config.getAttackCountMiniMessage(),
                config.getAttackCountWidth(),
                config.getInvolvedPlayersMiniMessage(),
                config.getInvolvedPlayersWidth(),
                config.getViewAttacksButtonMiniMessage(),
                config.getViewAttacksButtonWidth(),
                config.getBackButtonMiniMessage(),
                config.getBackButtonWidth(),
                placeholders
        );
    }

    private static final int DEFAULT_BUTTON_WIDTH = 150;
    private static final int DEFAULT_LABEL_WIDTH = 300;

    @Override
    public @NotNull Component title() {
        return MiniMessageUtil.parseOrPlain(menuTitleMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getMenuTitleWidth() {
        return menuTitleWidth > 0 ? menuTitleWidth : DEFAULT_LABEL_WIDTH;
    }

    public @NotNull Component getFightId() {
        return MiniMessageUtil.parseOrPlain(fightIdMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getFightIdWidth() {
        return fightIdWidth > 0 ? fightIdWidth : DEFAULT_LABEL_WIDTH;
    }

    public @NotNull Component getFightTime() {
        return MiniMessageUtil.parseOrPlain(fightTimeMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getFightTimeWidth() {
        return fightTimeWidth > 0 ? fightTimeWidth : DEFAULT_LABEL_WIDTH;
    }

    public @NotNull Component getAttackCount() {
        return MiniMessageUtil.parseOrPlain(attackCountMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getAttackCountWidth() {
        return attackCountWidth > 0 ? attackCountWidth : DEFAULT_LABEL_WIDTH;
    }

    public @NotNull Component getInvolvedPlayers() {
        return MiniMessageUtil.parseOrPlain(involvedPlayersMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getInvolvedPlayersWidth() {
        return involvedPlayersWidth > 0 ? involvedPlayersWidth : DEFAULT_LABEL_WIDTH;
    }

    public @NotNull Component getViewAttacksButton() {
        return MiniMessageUtil.parseOrPlain(viewAttacksButtonMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getViewAttacksButtonWidth() {
        return viewAttacksButtonWidth > 0 ? viewAttacksButtonWidth : DEFAULT_BUTTON_WIDTH;
    }

    public @NotNull Component getBackButton() {
        return MiniMessageUtil.parseOrPlain(backButtonMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getBackButtonWidth() {
        return backButtonWidth > 0 ? backButtonWidth : DEFAULT_BUTTON_WIDTH;
    }

    // Getters for raw MiniMessage strings (needed by generated config)
    public @NotNull String getMenuTitleMiniMessage() { return menuTitleMiniMessage; }
    public @NotNull String getFightIdMiniMessage() { return fightIdMiniMessage; }
    public @NotNull String getFightTimeMiniMessage() { return fightTimeMiniMessage; }
    public @NotNull String getAttackCountMiniMessage() { return attackCountMiniMessage; }
    public @NotNull String getInvolvedPlayersMiniMessage() { return involvedPlayersMiniMessage; }
    public @NotNull String getViewAttacksButtonMiniMessage() { return viewAttacksButtonMiniMessage; }
    public @NotNull String getBackButtonMiniMessage() { return backButtonMiniMessage; }

    @Contract(" -> new")
    public static @NotNull FightMenuConfig createTestConfig() {
        return new FightMenuConfig(
                "<red>Fight Details</red>",                             // menuTitleMiniMessage
                300,                                                     // menuTitleWidth
                "<gray>Fight ID: %fight_id%</gray>",                    // fightIdMiniMessage
                300,                                                     // fightIdWidth
                "<white>Time: %fight_start% - %fight_end%</white>",     // fightTimeMiniMessage
                400,                                                     // fightTimeWidth
                "<yellow>Attacks: %attack_count%</yellow>",             // attackCountMiniMessage
                200,                                                     // attackCountWidth
                "<aqua>Players Involved: %involved_players%</aqua>",    // involvedPlayersMiniMessage
                250,                                                     // involvedPlayersWidth
                "<gold>View Attacks</gold>",                            // viewAttacksButtonMiniMessage
                150,                                                     // viewAttacksButtonWidth
                "<gray>← Back</gray>",                                  // backButtonMiniMessage
                100,                                                     // backButtonWidth
                Map.of()
        );
    }
}
