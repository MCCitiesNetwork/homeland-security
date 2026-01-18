package net.democracycraft.homelandSecurity.api.gameplay.investigation;

import net.democracycraft.homelandSecurity.api.data.DtoMutable;
import net.democracycraft.homelandSecurity.api.data.investigation.InvestigationDto;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.ClueManager;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.Clue;
import net.democracycraft.homelandSecurity.api.gameplay.roles.perpetrator.Perpetrator;
import net.democracycraft.homelandSecurity.api.gameplay.roles.victim.Victim;
import net.democracycraft.homelandSecurity.api.gameplay.scene.CrimeScene;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;

import java.util.Collection;
import java.util.UUID;

public interface Investigation<VictimRoleType extends Victim, PerpetratorRoleType extends Perpetrator>
        extends DtoMutable<InvestigationDto> {

    void setStatus(InvestigationStatus status);

    void setTitle(Component title);

    Component getTitle();

    UUID getUniqueIdentifier();

    VictimRoleType getVictim();

    Collection<PerpetratorRoleType> getPerpetrators();

    InvestigationStatus getStatus();

    Location getCrimeLocation();

    /**
     * @return clue manager scoped to this investigation.
     */
    ClueManager getClueManager();

    Collection<Clue<?>> getClues();

    CrimeScene<?> getCrimeScene();

    boolean isClue(Clue<?> clue);

    boolean isSelfDefence();
}
