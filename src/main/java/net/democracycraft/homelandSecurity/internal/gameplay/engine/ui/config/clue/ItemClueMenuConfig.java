package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.clue;

import net.democracycraft.democracyLib.api.config.ConfigValue;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Range;

import java.util.Map;

public abstract class ItemClueMenuConfig extends OwnedClueMenuConfig{

    @ConfigValue(fieldName = "item-clue-display-width", comment = "The width of the item clue display in the clue menu")
    private final int itemClueDisplayWidth;
    @ConfigValue(fieldName = "item-clue-display-height", comment = "The height of the item clue display in the clue menu")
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
