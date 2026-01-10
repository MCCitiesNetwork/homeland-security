package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.clue;

import net.democracycraft.democracyLib.api.dialog.factory.DialogConfig;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.Range;

public abstract class ClueMenuConfig implements DialogConfig {

    private final @Range(from = 1, to = 1024) int clueTitleWidth;

    private final @Range(from = 1, to = 1024) int clueDescriptionWidth;

    private final Component title;

    protected ClueMenuConfig(@Range(from = 1, to = 1024) int clueTitleWidth, @Range(from = 1, to = 1024) int clueDescriptionWidth, Component title) {
        this.clueTitleWidth = clueTitleWidth;
        this.clueDescriptionWidth = clueDescriptionWidth;
        this.title = title;
    }

    public int getClueDescriptionWidth() {
        return clueDescriptionWidth;
    }

    public int getClueTitleWidth() {
        return clueTitleWidth;
    }

    @Override
    public Component title() {
        return title;
    }
}
