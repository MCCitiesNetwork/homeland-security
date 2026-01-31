package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.clue;

import net.democracycraft.democracyLib.api.config.ConfigValue;
import net.democracycraft.democracyLib.api.config.Configurable;
import net.democracycraft.democracyLib.api.data.SkinDto;
import net.kyori.adventure.text.Component;
import org.checkerframework.checker.units.qual.N;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.Range;

import java.util.Locale;
import java.util.Map;

@Configurable(name = "GeneratedCorpseClueMenuConfig")
public class CorpseClueMenuConfig extends OwnedClueMenuConfig{

    @ConfigValue(fieldName = "skin-value")
    private final String skinValue;

    @ConfigValue(fieldName = "skin-signature")
    private final String skinSignature;

    @ConfigValue(fieldName = "corpse-head-display-height")
    private final int corpseHeadDisplayHeight;

    @ConfigValue(fieldName = "corpse-head-display-width")
    private final int corpseHeadDisplayWidth;

    protected CorpseClueMenuConfig(
            @NotNull String clueName,
            @NotNull String clueDescription,
            @Range(from = 1, to = 1024) int clueTitleWidth,
            @Range(from = 1, to = 1024) int clueDescriptionWidth,
            @NotNull String ownerInfo,
            @NotNull String title,
            @NotNull String skinValue,
            @NotNull String skinSignature,
            @Range(from = 1, to = 256) int corpseHeadDisplayHeight,
            @Range(from = 1, to = 256) int corpseHeadDisplayWidth,
            @NotNull Map<String, String> placeholders
    ) {
        super(clueName, clueDescription, clueTitleWidth, clueDescriptionWidth, ownerInfo, title, placeholders);
        this.skinValue = skinValue;
        this.skinSignature = skinSignature;
        this.corpseHeadDisplayHeight = corpseHeadDisplayHeight;
        this.corpseHeadDisplayWidth = corpseHeadDisplayWidth;


    }

    public CorpseClueMenuConfig(@NotNull GeneratedCorpseClueMenuConfig config, @NotNull Map<String, String> placeholders) {
        super(
                config.getClueNameMiniMessage(),
                config.getClueDescriptionMiniMessage(),
                config.getClueTitleWidth(),
                config.getClueDescriptionWidth(),
                config.getOwnerInfoMiniMessage(),
                config.getClueMenuTitleMiniMessage(),
                placeholders
                );
        this.skinValue = config.getSkinValue();
        this.skinSignature = config.getSkinSignature();
        this.corpseHeadDisplayHeight = config.getCorpseHeadDisplayHeight();
        this.corpseHeadDisplayWidth = config.getCorpseHeadDisplayWidth();
    }

    public @Nullable SkinDto getCorpseSkin() {
        return SkinDto.of(skinValue, skinSignature);
    }

    public @Range(from = 1, to = 256) int getCorpseHeadDisplayHeight() {
        return corpseHeadDisplayHeight;
    }

    public @Range(from = 1, to = 256) int getCorpseHeadDisplayWidth() {
        return corpseHeadDisplayWidth;
    }
}
