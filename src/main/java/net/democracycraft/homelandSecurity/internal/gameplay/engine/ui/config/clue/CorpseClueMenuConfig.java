package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.clue;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Range;

import java.util.Map;

public class CorpseClueMenuConfig extends OwnedClueMenuConfig{

    private final int corpseHeadDisplayHeight;

    private final int corpseHeadDisplayWidth;

    protected CorpseClueMenuConfig(
            @NotNull String clueName,
            @NotNull String clueDescription,
            @Range(from = 1, to = 1024) int clueTitleWidth,
            @Range(from = 1, to = 1024) int clueDescriptionWidth,
            @NotNull String ownerInfo,
            @NotNull String title,
            @Range(from = 1, to = 256) int corpseHeadDisplayHeight,
            @Range(from = 1, to = 256) int corpseHeadDisplayWidth,
            @NotNull Map<String, String> placeholders
    ) {
        super(clueName, clueDescription, clueTitleWidth, clueDescriptionWidth, ownerInfo, title, placeholders);
        this.corpseHeadDisplayHeight = corpseHeadDisplayHeight;
        this.corpseHeadDisplayWidth = corpseHeadDisplayWidth;


    }

    public @Range(from = 1, to = 256) int getCorpseHeadDisplayHeight() {
        return corpseHeadDisplayHeight;
    }

    public @Range(from = 1, to = 256) int getCorpseHeadDisplayWidth() {
        return corpseHeadDisplayWidth;
    }
}
