package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.game;

import net.democracycraft.democracyLib.api.config.ConfigValue;
import net.democracycraft.democracyLib.api.config.Configurable;
import net.democracycraft.democracyLib.api.data.SkinDto;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.clue.CorpseClueMenuConfig;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Range;

import java.util.Map;

@Configurable(name = "GeneratedClueSearchInitMenuConfig")
public class ClueSearchInitMenuConfig extends CorpseClueMenuConfig {

    @ConfigValue(fieldName = "start-search-button-label", comment = "The label for the start search button")
    private final String startSearchButtonLabel;

    @ConfigValue(fieldName = "start-search-button-tooltip", comment = "The tooltip for the start search button")
    private final String startSearchButtonTooltip;

    @ConfigValue(fieldName = "start-search-button-width", comment = "The width of the start search button")
    private final int startSearchButtonWidth;

    @ConfigValue(fieldName = "close-button-minimessage", comment = "Button that closes this screen without starting the search")
    private final String closeButtonMiniMessage;

    @ConfigValue(fieldName = "close-button-width", comment = "The width of the close button")
    private final int closeButtonWidth;

    public ClueSearchInitMenuConfig(
            @NotNull String clueTitle,
            @NotNull String clueDescription,
            @Range(from = 1, to = 1024) int clueTitleWidth,
            @Range(from = 1, to = 1024) int clueDescriptionWidth,
            @NotNull String ownerInfo,
            @NotNull String title,
            @Range(from = 1, to = 256) int corpseHeadDisplayHeight,
            @Range(from = 1, to = 256) int corpseHeadDisplayWidth,
            @NotNull String startSearchButtonLabel,
            @NotNull String startSearchButtonTooltip,
            @Range(from = 1, to = 1024) int startSearchButtonWidth,
            @NotNull Map<String, String> placeholders
    ) {
        super(
                clueTitle,
                clueDescription,
                clueTitleWidth,
                clueDescriptionWidth,
                ownerInfo,
                title,
                corpseHeadDisplayHeight,
                corpseHeadDisplayWidth,
                placeholders
        );
        this.startSearchButtonLabel = startSearchButtonLabel;
        this.startSearchButtonTooltip = startSearchButtonTooltip;
        this.startSearchButtonWidth = startSearchButtonWidth;
        this.closeButtonMiniMessage = "";
        this.closeButtonWidth = 0;
    }


    public ClueSearchInitMenuConfig(@NotNull GeneratedClueSearchInitMenuConfig config, @NotNull Map<String, String>placeholders) {
        super(
                config.getClueNameMiniMessage(),
                config.getClueDescriptionMiniMessage(),
                config.getClueTitleWidth(),
                config.getClueDescriptionWidth(),
                config.getOwnerInfoMiniMessage(),
                config.getClueMenuTitleMiniMessage(),
                config.getCorpseHeadDisplayHeight(),
                config.getCorpseHeadDisplayWidth(),
               placeholders
        );
        this.startSearchButtonLabel = config.getStartSearchButtonLabel();
        this.startSearchButtonTooltip = config.getStartSearchButtonTooltip();
        this.startSearchButtonWidth = config.getStartSearchButtonWidth();
        this.closeButtonMiniMessage = config.getCloseButtonMiniMessage();
        this.closeButtonWidth = config.getCloseButtonWidth();
    }

    public @NotNull Component getCloseButton() {
        // No placeholders: a close label has nothing about the screen to say.
        return MiniMessageUtil.parseOrPlain(
                closeButtonMiniMessage == null || closeButtonMiniMessage.isBlank()
                        ? "<gray>Close" : closeButtonMiniMessage);
    }

    public int getCloseButtonWidth() {
        return closeButtonWidth > 0 ? closeButtonWidth : 116;
    }

    public @NotNull Component getStartSearchButtonLabel() {
        return MiniMessageUtil.parseOrPlain(startSearchButtonLabel,placeholders);
    }

    public @NotNull Component getStartSearchButtonTooltip() {
        return MiniMessageUtil.parseOrPlain(startSearchButtonTooltip,placeholders);
    }

    public int getStartSearchButtonWidth() {
        return startSearchButtonWidth;
    }


}
