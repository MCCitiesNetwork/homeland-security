package net.democracycraft.homelandSecurity.api.gameplay.investigation.clues;

import net.democracycraft.homelandSecurity.api.data.investigation.clues.OwnedClueDto;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * A {@link Clue} that is associated with an owning entity.
 * <p>
 * The owner is the entity whose item/projectile this clue represents.
 */
public interface OwnedClue<OwnedClueDataType extends OwnedClueDto> extends Clue<OwnedClueDataType> {

    @NotNull UUID getClueOwnerUniqueIdentifier();
}
