package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.tool;

import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Range;

public abstract class BlockToolMenuConfig extends ToolMenuConfig {

    private final @Range(from = 1, to = 256) int blockDisplayWidth;
    private final @Range(from = 1, to = 256) int blockDisplayHeight;

    public BlockToolMenuConfig(@Range(from = 1, to = 256) int blockDisplayWidth, @Range(from = 1, to = 256) int blockDisplayHeight, @Range(from = 1, to = 1024) int titleWidth, @Range(from = 1, to = 1024) int descriptionWidth, @NotNull Component title){
        super(titleWidth, descriptionWidth, title);
        this.blockDisplayWidth = blockDisplayWidth;
        this.blockDisplayHeight = blockDisplayHeight;
    }

    public int getBlockDisplayWidth(){
        return this.blockDisplayWidth;
    }

    public int getBlockDisplayHeight(){
        return this.blockDisplayHeight;
    }
}
