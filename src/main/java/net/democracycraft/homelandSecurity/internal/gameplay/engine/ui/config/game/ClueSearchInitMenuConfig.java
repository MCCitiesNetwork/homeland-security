package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.game;

import net.democracycraft.democracyLib.api.data.SkinDto;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.clue.CorpseClueMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.tool.scanner.InvestigationScannerMainMenuConfig;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.Range;

public class ClueSearchInitMenuConfig extends CorpseClueMenuConfig {

    private final Component startSearchButtonLabel;

    private final Component startSearchButtonTooltip;

    private final @Range(from = 1, to = 1024) int startSearchButtonWidth;

    public ClueSearchInitMenuConfig(
            @NotNull Component clueTitle,
            @NotNull Component clueDescription,
            @Range(from = 1, to = 1024) int clueTitleWidth,
            @Range(from = 1, to = 1024) int clueDescriptionWidth,
            @NotNull Component ownerInfo,
            @NotNull Component title,
            @Nullable SkinDto corpseSkin,
            @Range(from = 1, to = 256) int corpseHeadDisplayHeight,
            @Range(from = 1, to = 256) int corpseHeadDisplayWidth,
            @NotNull Component startSearchButtonLabel,
            @NotNull Component startSearchButtonTooltip,
            @Range(from = 1, to = 1024) int startSearchButtonWidth) {
        super(
                clueTitle,
                clueDescription,
                clueTitleWidth,
                clueDescriptionWidth,
                ownerInfo,
                title,
                corpseSkin,
                corpseHeadDisplayHeight,
                corpseHeadDisplayWidth
        );
        this.startSearchButtonLabel = startSearchButtonLabel;
        this.startSearchButtonTooltip = startSearchButtonTooltip;
        this.startSearchButtonWidth = startSearchButtonWidth;
    }

    public @NotNull Component getStartSearchButtonLabel() {
        return startSearchButtonLabel;
    }

    public @NotNull Component getStartSearchButtonTooltip() {
        return startSearchButtonTooltip;
    }

    public int getStartSearchButtonWidth() {
        return startSearchButtonWidth;
    }


}
