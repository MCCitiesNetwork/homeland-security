package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.tool;

import net.democracycraft.democracyLib.api.config.ConfigValue;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Range;

import java.util.Map;

public abstract class BlockToolMenuConfig extends ToolMenuConfig {

    @ConfigValue(fieldName = "block-display-width")
    private final int blockDisplayWidth;

    @ConfigValue(fieldName = "block-display-height")
    private final int blockDisplayHeight;

    public BlockToolMenuConfig(
            @Range(from = 1, to = 256) int blockDisplayWidth,
            @Range(from = 1, to = 256) int blockDisplayHeight,
            @Range(from = 1, to = 1024) int titleWidth,
            @Range(from = 1, to = 1024) int descriptionWidth,
            @NotNull String title,
            @NotNull Map<String, String> placeholders
            ){
        super(titleWidth, descriptionWidth, title, placeholders);
        this.blockDisplayWidth = blockDisplayWidth;
        this.blockDisplayHeight = blockDisplayHeight;
    }

    public @Range(from = 1, to = 256) int getBlockDisplayWidth(){
        return this.blockDisplayWidth;
    }

    public @Range(from = 1, to = 256) int getBlockDisplayHeight(){
        return this.blockDisplayHeight;
    }
}
