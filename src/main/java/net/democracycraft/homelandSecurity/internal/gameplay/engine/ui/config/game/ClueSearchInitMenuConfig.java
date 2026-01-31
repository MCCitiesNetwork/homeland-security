package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.game;

import net.democracycraft.democracyLib.api.config.ConfigValue;
import net.democracycraft.democracyLib.api.config.Configurable;
import net.democracycraft.democracyLib.api.data.SkinDto;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.clue.CorpseClueMenuConfig;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Range;

import java.util.Map;

@Configurable(name = "GeneratedClueSearchInitMenuConfig")
public class ClueSearchInitMenuConfig extends CorpseClueMenuConfig {

    @ConfigValue(fieldName = "start-search-button-label")
    private final String startSearchButtonLabel;

    @ConfigValue(fieldName = "start-search-button-tooltip")
    private final String startSearchButtonTooltip;

    @ConfigValue(fieldName = "start-search-button-width")
    private final int startSearchButtonWidth;

    public ClueSearchInitMenuConfig(
            @NotNull String clueTitle,
            @NotNull String clueDescription,
            @Range(from = 1, to = 1024) int clueTitleWidth,
            @Range(from = 1, to = 1024) int clueDescriptionWidth,
            @NotNull String ownerInfo,
            @NotNull String title,
            @NotNull SkinDto corpseSkin,
            @Range(from = 1, to = 256) int corpseHeadDisplayHeight,
            @Range(from = 1, to = 256) int corpseHeadDisplayWidth,
            @NotNull String startSearchButtonLabel,
            @NotNull String startSearchButtonTooltip,
            @Range(from = 1, to = 1024) int startSearchButtonWidth,
            @NotNull Map<String, String> placeholders
    ) {
        super(
                clueTitle,
                clueDescription,
                clueTitleWidth,
                clueDescriptionWidth,
                ownerInfo,
                title,
                corpseSkin.value(),
                corpseSkin.signature(),
                corpseHeadDisplayHeight,
                corpseHeadDisplayWidth,
                placeholders
        );
        this.startSearchButtonLabel = startSearchButtonLabel;
        this.startSearchButtonTooltip = startSearchButtonTooltip;
        this.startSearchButtonWidth = startSearchButtonWidth;
    }


    public ClueSearchInitMenuConfig(@NotNull GeneratedClueSearchInitMenuConfig config, @NotNull Map<String, String>placeholders) {
        super(
                config.getClueNameMiniMessage(),
                config.getClueDescriptionMiniMessage(),
                config.getClueTitleWidth(),
                config.getClueDescriptionWidth(),
                config.getOwnerInfoMiniMessage(),
                config.getClueMenuTitleMiniMessage(),
                config.getSkinValue(),
                config.getSkinSignature(),
                config.getCorpseHeadDisplayHeight(),
                config.getCorpseHeadDisplayWidth(),
               placeholders
        );
        this.startSearchButtonLabel = config.getStartSearchButtonLabel();
        this.startSearchButtonTooltip = config.getStartSearchButtonTooltip();
        this.startSearchButtonWidth = config.getStartSearchButtonWidth();
    }

    public @NotNull Component getStartSearchButtonLabel() {
        return MiniMessageUtil.parseOrPlain(startSearchButtonLabel,placeholders);
    }

    public @NotNull Component getStartSearchButtonTooltip() {
        return MiniMessageUtil.parseOrPlain(startSearchButtonTooltip,placeholders);
    }

    public int getStartSearchButtonWidth() {
        return startSearchButtonWidth;
    }


}
