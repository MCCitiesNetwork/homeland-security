package net.democracycraft.homelandSecurity.internal.gameplay.investigation;

import net.democracycraft.homelandSecurity.api.data.TimestampDto;
import net.democracycraft.homelandSecurity.api.data.investigation.InvestigationDto;
import net.democracycraft.homelandSecurity.api.data.investigation.clues.ClueDto;
import net.democracycraft.homelandSecurity.internal.data.investigation.InvestigationDtoImp;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.ClueManager;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.InvestigationStatus;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.Clue;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.management.ClueManagerImp;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.Objects;
import java.util.UUID;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.democracycraft.homelandSecurity.api.gameplay.roles.perpetrator.Perpetrator;
import net.democracycraft.homelandSecurity.api.gameplay.roles.victim.Victim;
import org.jspecify.annotations.NonNull;

/**
 * Base Investigation implementation.
 * <p>
 * Provides a per-investigation {@link ClueManager} instance.
 */
public abstract class InvestigationImp<VictimRoleType extends Victim, PerpetratorRoleType extends Perpetrator>
        implements Investigation<VictimRoleType, PerpetratorRoleType> {

    protected InvestigationStatus status;
    protected Component title;
    protected final UUID uniqueIdentifier;
    protected final ClueManager clueManager;
    protected final TimestampDto createdAt;

    protected InvestigationImp(@NotNull UUID uniqueIdentifier,
                               @NotNull Component title,
                               @NotNull InvestigationStatus status,
                               @NotNull Collection<Clue<?>> initialClues) {
        this.uniqueIdentifier = Objects.requireNonNull(uniqueIdentifier, "uniqueIdentifier");
        this.title = Objects.requireNonNull(title, "title");
        this.status = Objects.requireNonNull(status, "status");

        this.clueManager = new ClueManagerImp();
        for (Clue<?> clue : Objects.requireNonNull(initialClues, "initialClues")) {
            this.clueManager.addClue(clue);
        }
        this.createdAt = TimestampDto.now();
    }

    @Override
    public void setStatus(InvestigationStatus status) {
        this.status = Objects.requireNonNull(status, "status");
    }

    @Override
    public void setTitle(Component title) {
        this.title = Objects.requireNonNull(title, "title");
    }

    @Override
    public @NonNull Component getTitle() {
        return title;
    }

    @Override
    public @NonNull UUID getUniqueIdentifier() {
        return uniqueIdentifier;
    }

    @Override
    public @NonNull InvestigationStatus getStatus() {
        return status;
    }

    @Override
    public @NonNull ClueManager getClueManager() {
        return clueManager;
    }

    @Override
    public @NotNull InvestigationDto toDto() {
        final String titlePlainText = PlainTextComponentSerializer.plainText().serialize(getTitle());
        final String statusString = getStatus().name();

        final java.util.List<? extends ClueDto> clueDtos = getClues().stream()
                .map(Clue::toDto)
                .toList();

        return new InvestigationDtoImp(
                getUniqueIdentifier(),
                titlePlainText,
                statusString,
                createdAt,
                clueDtos
        );
    }
}
