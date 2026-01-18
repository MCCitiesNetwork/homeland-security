package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.clue;

import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Range;

public abstract class ItemClueMenuConfig extends OwnedClueMenuConfig{

    private final @Range(from = 1, to = 256) int itemClueDisplayWidth;
    private  final @Range(from = 1, to = 256) int itemClueDisplayHeight;

    public ItemClueMenuConfig(@NotNull Component clueTitle, @NotNull Component clueDescription, @Range(from = 1, to = 1024) int clueTitleWidth, @Range(from = 1, to = 1024) int clueDescriptionWidth, @NotNull Component ownerName, @NotNull Component title, @Range(from = 1, to = 256) int itemClueDisplayWidth, @Range(from = 1, to = 256) int itemClueDisplayHeight) {
        super(clueTitle, clueDescription, clueTitleWidth, clueDescriptionWidth, ownerName, title);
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
