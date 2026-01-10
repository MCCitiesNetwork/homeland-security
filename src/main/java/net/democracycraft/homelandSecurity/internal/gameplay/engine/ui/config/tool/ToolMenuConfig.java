package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.tool;

import net.democracycraft.democracyLib.api.dialog.factory.DialogConfig;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Range;

public abstract class ToolMenuConfig implements DialogConfig {

    private final @Range(from = 1, to = 1024) int titleWidth;

    private final @Range(from = 1, to = 1024) int descriptionWidth;

    private final Component title;

    protected ToolMenuConfig(@Range(from = 1, to = 1024) int titleWidth, @Range(from = 1, to = 1024) int descriptionWidth, @NotNull Component title) {
        this.titleWidth = titleWidth;
        this.descriptionWidth = descriptionWidth;
        this.title = title;
    }

    public @Range(from = 1, to = 1024) int titleWidth() {
        return titleWidth;
    }

    public  @Range(from = 1, to = 1024) int descriptionWidth() {
        return descriptionWidth;
    }

    @Override
    public Component title() {
        return title;
    }
}
