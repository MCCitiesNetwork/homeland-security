package com.minecraftcitiesnetwork.homelandsecurity.investigation.clue;

import com.minecraftcitiesnetwork.homelandsecurity.api.data.KeyedDescribableDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.data.LocationDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.ClueDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.data.DescribableDto;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * The columns every clue table has: {@code ItemClue}, {@code PlayerCorpseClue} and
 * {@code TameableCorpseClue}. Each row is built from these and gives them back, so the clue
 * modules convert them in one place.
 * <p>
 * Not stored as such: the rows stay flat, one component per column, for MyBatis to fill.
 */
public record ClueColumns(
        @NotNull String keyName,
        @NotNull String namespace,
        @NotNull String name,
        @NotNull String description,
        @NotNull UUID investigationUuid,
        @NotNull UUID clueUniqueIdentifier,
        @NotNull String clueType,
        @NotNull UUID worldUniqueIdentifier,
        double clueXLocation,
        double clueYLocation,
        double clueZLocation
) {

    /** The shared columns of a clue saved under this case and type. */
    public static @NotNull ClueColumns of(@NotNull UUID investigationUuid, @NotNull ClueDto clue,
                                          @NotNull String clueType) {
        KeyedDescribableDto keyed = clue.keyedDescribable();
        LocationDto location = clue.location();
        return new ClueColumns(
                keyed.keyValue(),
                keyed.keyNamespace(),
                keyed.describable().namePlainText(),
                keyed.describable().descriptionPlainText(),
                investigationUuid,
                clue.uniqueIdentifier(),
                clueType,
                location.world(),
                location.x(),
                location.y(),
                location.z());
    }

    public @NotNull LocationDto location() {
        return LocationDto.of(worldUniqueIdentifier, clueXLocation, clueYLocation, clueZLocation);
    }

    public @NotNull KeyedDescribableDto keyedDescribable() {
        return new KeyedDescribableDto(namespace, keyName, new DescribableDto(name, description));
    }
}
