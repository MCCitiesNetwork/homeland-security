package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.clue;

import net.democracycraft.democracyLib.api.config.ConfigValue;
import net.democracycraft.democracyLib.api.dialog.factory.DialogConfig;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Range;

import java.util.Map;

public abstract class ClueMenuConfig implements DialogConfig {

    @ConfigValue(fieldName = "clue-title-width")
    private final int clueTitleWidth;

    @ConfigValue(fieldName = "clue-description-width")
    private final int clueDescriptionWidth;

    @ConfigValue(fieldName = "clue-menu-title-minimessage")
    private final String clueMenuTitleMiniMessage;

    @ConfigValue(fieldName = "clue-name-minimessage")
    private final String clueNameMiniMessage;

    @ConfigValue(fieldName = "clue-description-minimessage")
    private final String clueDescriptionMiniMessage;

    protected final Map<String, String> placeholders;

    protected ClueMenuConfig(
            @Range(from = 1, to = 1024) int clueTitleWidth,
            @Range(from = 1, to = 1024) int clueDescriptionWidth,
            @NotNull String clueMenuTitleMiniMessage,
            @NotNull String clueNameMiniMessage,
            @NotNull String clueDescriptionMiniMessage,
            @NotNull Map<String, String> placeholders) {
        this.clueTitleWidth = clueTitleWidth;
        this.clueDescriptionWidth = clueDescriptionWidth;
        this.clueMenuTitleMiniMessage = clueMenuTitleMiniMessage;
        this.clueNameMiniMessage = clueNameMiniMessage;
        this.clueDescriptionMiniMessage = clueDescriptionMiniMessage;
        this.placeholders = placeholders;
    }

    public @NotNull Component getClueName() {
        return MiniMessageUtil.parseOrPlain(clueNameMiniMessage, placeholders);
    }

    public @NotNull Component getClueDescription() {
        return MiniMessageUtil.parseOrPlain(clueDescriptionMiniMessage, placeholders);
    }

    public int getClueDescriptionWidth() {
        return clueDescriptionWidth;
    }

    public int getClueTitleWidth() {
        return clueTitleWidth;
    }

    @Override
    public @NotNull Component title() {
        return MiniMessageUtil.parseOrPlain(clueMenuTitleMiniMessage, placeholders);
    }
}
