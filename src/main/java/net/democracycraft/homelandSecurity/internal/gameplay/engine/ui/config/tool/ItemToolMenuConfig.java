package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.tool;

import net.democracycraft.democracyLib.api.config.ConfigValue;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Range;

import java.util.Map;

public abstract class ItemToolMenuConfig extends ToolMenuConfig {

    @ConfigValue(fieldName = "item-display-width")
    private final int itemDisplayWidth;
    @ConfigValue(fieldName = "item-display-height")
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
