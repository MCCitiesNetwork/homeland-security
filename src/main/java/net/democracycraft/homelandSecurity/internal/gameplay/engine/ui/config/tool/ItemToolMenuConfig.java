package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.tool;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Range;

import java.util.Map;

public abstract class ItemToolMenuConfig extends ToolMenuConfig {

    private final int itemDisplayWidth;
    private final int itemDisplayHeight;

    public ItemToolMenuConfig(
            @Range(from = 1, to = 256)int itemDisplayWidth,
            @Range(from = 1, to = 256) int itemDisplayHeight,
            @Range(from = 1, to = 1024) int titleWidth,
            @Range(from = 1, to = 1024) int descriptionWidth,
            @NotNull String title,
            @NotNull Map<String, String> placeholders
    ){
        super(titleWidth, descriptionWidth, title, placeholders);
        this.itemDisplayWidth = itemDisplayWidth;
        this.itemDisplayHeight = itemDisplayHeight;
    }

    public @Range(from = 1, to = 256) int getItemDisplayWidth(){
        return this.itemDisplayWidth;
    }

    public @Range(from = 1, to = 256) int getItemDisplayHeight(){
        return this.itemDisplayHeight;
    }

}
