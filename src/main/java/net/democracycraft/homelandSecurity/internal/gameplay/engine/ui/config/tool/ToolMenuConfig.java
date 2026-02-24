package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.tool;

import net.democracycraft.democracyLib.api.config.ConfigValue;
import net.democracycraft.democracyLib.api.dialog.factory.DialogConfig;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Range;

import java.util.Map;

public abstract class ToolMenuConfig implements DialogConfig {

    @ConfigValue(fieldName = "title-width", comment = "The width of the tool title area in the menu")
    private final int titleWidth;

    @ConfigValue(fieldName = "description-width", comment = "The width of the tool description area in the menu")
    private final int descriptionWidth;

    @ConfigValue(fieldName = "title-mini-message", comment = "The MiniMessage title of the tool menu")
    private final String title;

    protected final Map<String,String> placeholders;

    protected ToolMenuConfig(@Range(from = 1, to = 1024) int titleWidth, @Range(from = 1, to = 1024) int descriptionWidth, @NotNull String title, Map<String, String> placeholders) {
        this.titleWidth = titleWidth;
        this.descriptionWidth = descriptionWidth;
        this.title = title;
        this.placeholders = placeholders;
    }

    public @Range(from = 1, to = 1024) int titleWidth() {
        return titleWidth;
    }

    public  @Range(from = 1, to = 1024) int descriptionWidth() {
        return descriptionWidth;
    }

    @Override
    public Component title() {
        return MiniMessageUtil.parseOrPlain(title,placeholders);
    }
}
