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
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.UUID;

public interface Investigation<VictimRoleType extends Victim, PerpetratorRoleType extends Perpetrator>
        extends DtoMutable<InvestigationDto> {

    void setStatus(InvestigationStatus status);

    void setTitle(Component title);

    @NotNull Component getTitle();

    @NotNull UUID getUniqueIdentifier();

    @NotNull VictimRoleType getVictim();

    @NotNull Collection<PerpetratorRoleType> getPerpetrators();

    @NotNull InvestigationStatus getStatus();

    @NotNull Location getCrimeLocation();

    /**
     * @return clue manager scoped to this investigation.
     */
    @NotNull ClueManager getClueManager();

    @NotNull Collection<Clue<?>> getClues();

    @NotNull CrimeScene<?> getCrimeScene();

    boolean isClue(Clue<?> clue);

    boolean isSelfDefence();
}
