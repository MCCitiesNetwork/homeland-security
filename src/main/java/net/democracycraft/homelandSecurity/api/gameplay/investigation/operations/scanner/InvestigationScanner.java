package net.democracycraft.homelandSecurity.api.gameplay.investigation.operations.scanner;

import io.papermc.paper.dialog.Dialog;
import net.democracycraft.homelandSecurity.api.gameplay.engine.activable.EventActivable;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.Clue;
import org.bukkit.event.player.PlayerInteractEvent;

import java.util.Optional;

public interface InvestigationScanner extends EventActivable<Clue, PlayerInteractEvent> {

    Optional<Investigation> scanClue(Clue clue);

    Dialog getMenu();



}
