package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.clue;

import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Range;

public abstract class OwnedClueMenuConfig extends ClueMenuConfig {

    private final Component ownerInfo;

    protected OwnedClueMenuConfig(@NotNull Component clueTitle, @NotNull Component clueDescription, @Range(from = 1, to = 1024) int clueTitleWidth, @Range(from = 1, to = 1024) int clueDescriptionWidth, @NotNull Component ownerInfo, @NotNull Component title) {
        super(clueTitleWidth, clueDescriptionWidth, title, clueTitle, clueDescription);
        this.ownerInfo = ownerInfo;
    }

    public @NotNull Component getOwnerInfo() {
        return ownerInfo;
    }
}
