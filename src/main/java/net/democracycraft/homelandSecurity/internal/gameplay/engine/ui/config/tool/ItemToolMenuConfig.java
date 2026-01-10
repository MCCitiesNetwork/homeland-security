package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.tool;

import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.Range;

public abstract class ItemToolMenuConfig extends ToolMenuConfig {

    private final @Range(from = 1, to = 256) int itemDisplayWidth;
    private final @Range(from = 1, to = 256) int itemDisplayHeight;

    public ItemToolMenuConfig(@Range(from = 1, to = 256)int itemDisplayWidth, @Range(from = 1, to = 256) int itemDisplayHeight, @Range(from = 1, to = 1024) int titleWidth, @Range(from = 1, to = 1024) int descriptionWidth, Component title){
        super(titleWidth, descriptionWidth, title);
        this.itemDisplayWidth = itemDisplayWidth;
        this.itemDisplayHeight = itemDisplayHeight;
    }

    public int getItemDisplayWidth(){
        return this.itemDisplayWidth;
    }

    public int getItemDisplayHeight(){
        return this.itemDisplayHeight;
    }

}
