package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.clue;

import net.democracycraft.democracyLib.api.config.ConfigValue;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Range;

import java.util.Map;

public abstract class OwnedClueMenuConfig extends ClueMenuConfig {

    @ConfigValue(fieldName = "owner-info-mini-message", comment = "The MiniMessage formatted owner info section, includes %owner_name% placeholder")
    private final String ownerInfoMiniMessage;

    protected OwnedClueMenuConfig(
            @NotNull String clueNameMiniMessage,
            @NotNull String clueDescriptionMiniMessage,
            @Range(from = 1, to = 1024) int clueTitleWidth,
            @Range(from = 1, to = 1024) int clueDescriptionWidth,
            @NotNull String ownerInfoMiniMessage,
            @NotNull String clueMenuTitleMiniMessage,
            @NotNull Map<String,String> placeholders) {
        super(clueTitleWidth, clueDescriptionWidth, clueMenuTitleMiniMessage, clueNameMiniMessage, clueDescriptionMiniMessage, placeholders);
        this.ownerInfoMiniMessage = ownerInfoMiniMessage;
    }

    public @NotNull Component getOwnerInfo(Map<String,String> placeholders) {
        return MiniMessageUtil.parseOrPlain(ownerInfoMiniMessage, placeholders);
    }
}
