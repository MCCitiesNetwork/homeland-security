package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.clue;

import net.democracycraft.democracyLib.api.data.SkinDto;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.Range;

public class CorpseClueMenuConfig extends OwnedClueMenuConfig{

    private final SkinDto corpseSkin;

    private final @Range(from = 1, to = 256) int corpseHeadDisplayHeight;

    private final @Range(from = 1, to = 256) int corpseHeadDisplayWidth;

    protected CorpseClueMenuConfig(@NotNull Component clueTitle, @NotNull Component clueDescription, @Range(from = 1, to = 1024) int clueTitleWidth, @Range(from = 1, to = 1024) int clueDescriptionWidth, @NotNull Component ownerInfo, @NotNull Component title, @Nullable SkinDto corpseSkin, @Range(from = 1, to = 256) int corpseHeadDisplayHeight, @Range(from = 1, to = 256) int corpseHeadDisplayWidth) {
        super(clueTitle, clueDescription, clueTitleWidth, clueDescriptionWidth, ownerInfo, title);
        this.corpseSkin = corpseSkin;
        this.corpseHeadDisplayHeight = corpseHeadDisplayHeight;
        this.corpseHeadDisplayWidth = corpseHeadDisplayWidth;
    }

    public @Nullable SkinDto getCorpseSkin() {
        return corpseSkin;
    }

    public @Range(from = 1, to = 256) int getCorpseHeadDisplayHeight() {
        return corpseHeadDisplayHeight;
    }

    public @Range(from = 1, to = 256) int getCorpseHeadDisplayWidth() {
        return corpseHeadDisplayWidth;
    }
}
