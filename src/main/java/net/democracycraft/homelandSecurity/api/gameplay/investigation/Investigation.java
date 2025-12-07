package net.democracycraft.homelandSecurity.api.gameplay.investigation;

import net.democracycraft.homelandSecurity.api.gameplay.corpse.Corpse;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.Clue;
import net.democracycraft.homelandSecurity.api.gameplay.roles.perpetrator.Perpetrator;
import net.democracycraft.homelandSecurity.api.gameplay.roles.victim.Victim;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;

import java.util.List;
import java.util.UUID;

public interface Investigation {

    void setStatus(InvestigationStatus status);

    void setTitle(Component title);

    Component getTitle();

    UUID getUniqueIdentifier();

    Victim getVictim();

    List<Perpetrator> getPerpetrators();

    InvestigationStatus getStatus();

    Location getCrimeLocation();

    List<Clue> getClues();

    boolean isClue(Clue clue);

    boolean isCorpse(Corpse corpse);

    boolean isSelfDefence();
}
