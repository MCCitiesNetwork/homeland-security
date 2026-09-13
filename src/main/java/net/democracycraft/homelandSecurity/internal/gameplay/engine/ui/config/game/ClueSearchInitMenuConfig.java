package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.game;

import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.clue.CorpseClueMenuConfig;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Range;

import java.util.Map;

public class ClueSearchInitMenuConfig extends CorpseClueMenuConfig {

    private final String startSearchButtonLabel;

    private final String startSearchButtonTooltip;

    private final int startSearchButtonWidth;

    private final String closeButtonMiniMessage;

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


    public ClueSearchInitMenuConfig(@NotNull ClueSearchInitMenuSettings settings, @NotNull Map<String, String>placeholders) {
        super(
                settings.clueNameMiniMessage(),
                settings.clueDescriptionMiniMessage(),
                settings.clueTitleWidth(),
                settings.clueDescriptionWidth(),
                settings.ownerInfoMiniMessage(),
                settings.clueMenuTitleMiniMessage(),
                settings.corpseHeadDisplayHeight(),
                settings.corpseHeadDisplayWidth(),
               placeholders
        );
        this.startSearchButtonLabel = settings.startSearchButtonLabel();
        this.startSearchButtonTooltip = settings.startSearchButtonTooltip();
        this.startSearchButtonWidth = settings.startSearchButtonWidth();
        this.closeButtonMiniMessage = settings.closeButtonMiniMessage();
        this.closeButtonWidth = settings.closeButtonWidth();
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
