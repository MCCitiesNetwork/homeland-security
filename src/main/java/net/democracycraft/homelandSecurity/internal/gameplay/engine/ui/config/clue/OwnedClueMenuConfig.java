package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.clue;

import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Range;

public abstract class OwnedClueMenuConfig extends ClueMenuConfig {

    private final Component ownerName;

    protected OwnedClueMenuConfig(@Range(from = 1, to = 1024) int clueTitleWidth, @Range(from = 1, to = 1024) int clueDescriptionWidth, @NotNull Component ownerName, @NotNull Component title) {
        super(clueTitleWidth, clueDescriptionWidth, title);
        this.ownerName = ownerName;
    }

    public @NotNull Component getOwnerName() {
        return ownerName;
    }
}
