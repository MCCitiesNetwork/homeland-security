package net.democracycraft.homelandSecurity.api.gameplay.tool.scanner;

import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.Clue;
import net.democracycraft.homelandSecurity.api.gameplay.tool.LocationTool;
import net.democracycraft.homelandSecurity.api.gameplay.tool.MenuTool;
import net.democracycraft.homelandSecurity.api.gameplay.tool.PlayerCooldownTool;
import org.bukkit.event.player.PlayerInteractEvent;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;


public interface InvestigationScanner extends MenuTool<PlayerInteractEvent>, LocationTool<PlayerInteractEvent>, PlayerCooldownTool<PlayerInteractEvent> {

    @NotNull Optional<Investigation<?,?>> scanClue(@NotNull Clue<?> clue);

}
