package net.democracycraft.homelandSecurity.api.gameplay.tool.scanner;

import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.Clue;
import net.democracycraft.homelandSecurity.api.gameplay.tool.BlockTool;
import net.democracycraft.homelandSecurity.api.gameplay.tool.MenuTool;
import org.bukkit.event.player.PlayerInteractEvent;

import java.util.Optional;


public interface InvestigationScanner extends BlockTool<Clue<?>, PlayerInteractEvent>, MenuTool<Clue<?>, PlayerInteractEvent> {

    Optional<Investigation<?,?>> scanClue(Clue<?> clue);

}
