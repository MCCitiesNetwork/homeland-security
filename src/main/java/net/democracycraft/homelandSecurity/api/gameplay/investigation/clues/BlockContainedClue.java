package net.democracycraft.homelandSecurity.api.gameplay.investigation.clues;

import org.bukkit.block.Block;

public interface BlockContainedClue extends ItemClue {

    Block getContainerBlock();
}
