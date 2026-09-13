package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.clue;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Range;

import java.util.Map;

public abstract class ItemClueMenuConfig extends OwnedClueMenuConfig{

    private final int itemClueDisplayWidth;
    private final int itemClueDisplayHeight;

    public ItemClueMenuConfig(
            @NotNull String clueName,
            @NotNull String clueDescription,
            @Range(from = 1, to = 1024) int clueTitleWidth,
            @Range(from = 1, to = 1024) int clueDescriptionWidth,
            @NotNull String ownerName,
            @NotNull String title,
            @Range(from = 1, to = 256) int itemClueDisplayWidth,
            @Range(from = 1, to = 256) int itemClueDisplayHeight,
            @NotNull Map<String, String> placeholders) {
        super(clueName, clueDescription, clueTitleWidth, clueDescriptionWidth, ownerName, title, placeholders);
        this.itemClueDisplayWidth = itemClueDisplayWidth;
        this.itemClueDisplayHeight = itemClueDisplayHeight;
    }

    public @Range(from = 1, to = 256) int itemClueDisplayWidth() {
        return itemClueDisplayWidth;
    }

    public @Range(from = 1, to = 256) int itemClueDisplayHeight() {
        return itemClueDisplayHeight;
    }

}
